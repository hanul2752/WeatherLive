package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Failed requests keep the last good data; retries and refresh spacing. */
public class KeepLastDataTest {
    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;
    private static final long NOW = 1_800_000_000_000L;

    private static JSONObject at(long time) throws Exception {
        return new JSONObject().put("fetchedAt", time).put("lat", 37.5).put("lon", 127.0);
    }

    @Test
    public void partsKeepTheirTimeAndExpire() throws Exception {
        JSONObject good = at(NOW).put("radar", new JSONArray().put("a"));
        JSONObject second = at(NOW + HOUR);
        assertTrue(ExtrasRepository.keep(good, second, "radar", 24 * HOUR));
        assertEquals(1, second.getJSONArray("radar").length());
        assertEquals(NOW, ExtrasRepository.fetchedAt(second, "radar"));
        // Kept again and again, the age still counts from the real fetch.
        JSONObject late = at(NOW + 25 * HOUR);
        assertFalse(ExtrasRepository.keep(second, late, "radar", 24 * HOUR));
        assertFalse(late.has("radar"));
        assertFalse(ExtrasRepository.keep(null, late, "radar", 24 * HOUR));
        assertFalse(ExtrasRepository.keep(good, late, "satellite", 24 * HOUR));
    }

    @Test
    public void airKeepsStationOfTheReadings() throws Exception {
        JSONObject good =
                at(NOW).put("air", new JSONObject().put("pm10Value", "31"))
                        .put("station", "마포구")
                        .put("nearby", true);
        // The failed request had already picked another station.
        JSONObject failed = at(NOW + HOUR).put("station", "용산구");
        AirRepository.keepAir(good, failed);
        assertEquals("31", failed.getJSONObject("air").getString("pm10Value"));
        assertEquals("마포구", failed.getString("station"));

        JSONObject elsewhere = at(NOW + HOUR).put("lat", 35.1);
        AirRepository.keepAir(good, elsewhere);
        assertFalse(elsewhere.has("air"));
        JSONObject tooLate = at(NOW + 4 * HOUR);
        AirRepository.keepAir(good, tooLate);
        assertFalse(tooLate.has("air"));
    }

    @Test
    public void uvKeepsItsIssueTime() throws Exception {
        JSONObject good =
                at(NOW).put("uv", new JSONObject().put("h0", "3")).put("uvIssue", "2026122406");
        JSONObject failed = at(NOW + HOUR);
        AirRepository.keepUv(good, failed);
        assertEquals("2026122406", failed.getString("uvIssue"));
        assertTrue(failed.has("uv"));
    }

    @Test
    public void nationwideCityKeepsLastValues() throws Exception {
        // Saved by an older version: no time per city.
        JSONObject seoul = new JSONObject().put("name", "서울").put("temp", 3.5).put("sky", 4);
        JSONObject last =
                new JSONObject().put("fetchedAt", NOW).put("cities", new JSONArray().put(seoul));
        JSONObject failed = new JSONObject().put("name", "서울").put("error", "연결 실패");
        NationalRepository.keepCity(last, failed, NOW + HOUR);
        assertEquals(3.5, failed.getDouble("temp"), 0);
        assertEquals("cloud", NationalRepository.icon(failed));
        assertFalse(failed.has("vec"));
        JSONObject data =
                new JSONObject()
                        .put("fetchedAt", NOW + HOUR)
                        .put("cities", new JSONArray().put(failed));
        assertEquals(NOW, NationalRepository.dataTime(data));

        JSONObject busan = new JSONObject().put("name", "부산");
        NationalRepository.keepCity(last, busan, NOW + HOUR);
        assertFalse(busan.has("temp"));
        JSONObject late = new JSONObject().put("name", "서울");
        NationalRepository.keepCity(data, late, NOW + 25 * HOUR);
        assertFalse(late.has("temp"));
        JSONObject fresh = new JSONObject().put("name", "서울").put("temp", 1.0);
        NationalRepository.keepCity(last, fresh, NOW + HOUR);
        assertEquals(1.0, fresh.getDouble("temp"), 0);
        assertEquals(NOW + HOUR, fresh.getLong("at"));
    }

    @Test
    public void stationLookupIsTriedAgain() throws Exception {
        assertTrue(AirRepository.needsLookup(null, NOW));
        assertTrue(AirRepository.needsLookup(JSONObject.NULL, NOW));
        assertFalse(AirRepository.needsLookup(new JSONArray().put(37.5).put(127.0), NOW));
        assertFalse(AirRepository.needsLookup(NOW - HOUR, NOW));
        assertTrue(AirRepository.needsLookup(NOW - 24 * HOUR, NOW));
        // As read back from the saved file.
        JSONObject saved = new JSONObject(new JSONObject().put("x", NOW - HOUR).toString());
        assertFalse(AirRepository.needsLookup(saved.opt("x"), NOW));
    }

    @Test
    public void unlockWithinTenMinutesIsSkipped() {
        assertTrue(WallpaperSessionService.recent(NOW - 9 * MIN, NOW));
        assertFalse(WallpaperSessionService.recent(NOW - 10 * MIN, NOW));
        assertFalse(WallpaperSessionService.recent(0L, NOW));
        assertFalse(WallpaperSessionService.recent(NOW + MIN, NOW));
    }

    @Test
    public void clearSkyAlwaysHasSunOrMoon() {
        for (int month = 1; month <= 12; month++) {
            String expected =
                    month >= 3 && month <= 5
                            ? "petals"
                            : month >= 9 && month <= 11 ? "leaves" : "sun";
            assertEquals(expected, WeatherRules.select(0, 0, month, 37.5));
        }
    }
}
