package kr.weathermood.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Current weather of 20 cities for the nationwide map: temperature from the
 * ultra-short observation, sky from the first hour of the ultra-short
 * forecast. Stored as JSON; "nationalAt" in the preferences signals the UI.
 */
final class NationalRepository {
    /** name, latitude, longitude (KMA mid-term city points). */
    static final Object[][] CITIES = {
        {"서울", 37.5668260, 126.9786523},
        {"인천", 37.4560045, 126.7052581},
        {"수원", 37.2635847, 127.0287159},
        {"춘천", 37.8814017, 127.7297721},
        {"강릉", 37.7521117, 128.8759062},
        {"울릉도", 37.5061926, 130.8604368},
        {"홍성", 36.6013576, 126.6608324},
        {"청주", 36.6346640, 127.4884743},
        {"대전", 36.3505389, 127.3848348},
        {"안동", 36.5684608, 128.7295874},
        {"포항", 36.0189954, 129.3431646},
        {"전주", 35.8240732, 127.1481438},
        {"대구", 35.8713803, 128.6018055},
        {"울산", 35.5395955, 129.3116034},
        {"광주", 35.1601038, 126.8516300},
        {"창원", 35.2279398, 128.6818341},
        {"부산", 35.1797375, 129.0750678},
        {"목포", 34.8118309, 126.3922354},
        {"여수", 34.7604011, 127.6623313},
        {"제주", 33.4889179, 126.4982291},
    };

    private static final long REFRESH_MS = 30 * 60 * 1000L;
    private static final AtomicBoolean busy = new AtomicBoolean();

    private NationalRepository() {}

    static File file(Context context) {
        return new File(context.getFilesDir(), "national.json");
    }

    static JSONObject load(Context context) {
        try {
            return new JSONObject(
                    new String(Files.readAllBytes(file(context).toPath()), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            return null;
        }
    }

    static void refresh(Context context, boolean force) {
        Context app = context.getApplicationContext();
        SharedPreferences prefs = Settings.get(app);
        String key = ApiKeys.key(prefs, ApiKeys.SHORT);
        if (key.isEmpty()) {
            return;
        }
        JSONObject current = load(app);
        if (!force
                && current != null
                && System.currentTimeMillis() - current.optLong("fetchedAt") < REFRESH_MS) {
            return;
        }
        if (!busy.compareAndSet(false, true)) {
            return;
        }
        new Thread(
                        () -> {
                            ExecutorService pool = Executors.newFixedThreadPool(4);
                            try {
                                Instant now = Instant.now();
                                List<Future<JSONObject>> jobs = new ArrayList<>();
                                for (Object[] city : CITIES) {
                                    jobs.add(
                                            pool.submit(
                                                    () ->
                                                            city(
                                                                    key,
                                                                    (String) city[0],
                                                                    (Double) city[1],
                                                                    (Double) city[2],
                                                                    now)));
                                }
                                JSONArray cities = new JSONArray();
                                String firstError = "";
                                for (Future<JSONObject> job : jobs) {
                                    JSONObject c = job.get(60, TimeUnit.SECONDS);
                                    keepCity(current, c, now.toEpochMilli());
                                    cities.put(c);
                                    if (firstError.isEmpty() && !c.optString("error").isEmpty()) {
                                        firstError = c.optString("error");
                                    }
                                }
                                JSONObject result =
                                        new JSONObject()
                                                .put("fetchedAt", System.currentTimeMillis())
                                                .put("cities", cities)
                                                .put("error", firstError);
                                File out = file(app);
                                File tmp = new File(out.getPath() + ".tmp");
                                try (FileOutputStream stream = new FileOutputStream(tmp)) {
                                    stream.write(
                                            result.toString().getBytes(StandardCharsets.UTF_8));
                                }
                                if (!tmp.renameTo(out)) {
                                    throw new IOException("전국날씨를 저장하지 못했습니다");
                                }
                            } catch (Exception e) {
                                // Keep the previous map; the next refresh tries again.
                            } finally {
                                pool.shutdownNow();
                                prefs.edit()
                                        .putLong("nationalAt", System.currentTimeMillis())
                                        .apply();
                                busy.set(false);
                            }
                        },
                        "national")
                .start();
    }

    /**
     * Marks a city with the time of its values. When the request failed, the last good values of
     * the same city stay, with their own time, for up to a day.
     */
    static void keepCity(JSONObject last, JSONObject c, long now) throws JSONException {
        if (c.has("temp")) {
            c.put("at", now);
            return;
        }
        JSONArray cities = last == null ? null : last.optJSONArray("cities");
        for (int i = 0; cities != null && i < cities.length(); i++) {
            JSONObject old = cities.getJSONObject(i);
            if (!old.optString("name").equals(c.optString("name")) || !old.has("temp")) {
                continue;
            }
            long at = old.optLong("at", last.optLong("fetchedAt"));
            if (now - at > ExtrasRepository.KEEP_MS) {
                return;
            }
            for (String field : new String[] {"temp", "pty", "vec", "wsd", "sky"}) {
                c.put(field, old.opt(field));
            }
            c.put("at", at);
            return;
        }
    }

    /** Time of the newest city values; stays the same while only kept values are shown. */
    static long dataTime(JSONObject data) {
        long newest = 0;
        JSONArray cities = data.optJSONArray("cities");
        for (int i = 0; cities != null && i < cities.length(); i++) {
            JSONObject c = cities.optJSONObject(i);
            if (c != null) {
                newest = Math.max(newest, c.optLong("at"));
            }
        }
        return newest > 0 ? newest : data.optLong("fetchedAt");
    }

    static JSONObject city(String key, String name, double lat, double lon, Instant now)
            throws JSONException {
        JSONObject c = new JSONObject().put("name", name).put("lat", lat).put("lon", lon);
        int[] grid = KmaLogic.grid(lat, lon);
        try {
            JSONArray obs = withFallback(key, "getUltraSrtNcst", KmaLogic.base(now, false), grid);
            for (int i = 0; i < obs.length(); i++) {
                JSONObject o = obs.getJSONObject(i);
                if (o.optString("category").equals("T1H")) {
                    c.put("temp", o.getDouble("obsrValue"));
                } else if (o.optString("category").equals("PTY")) {
                    c.put("pty", o.optInt("obsrValue"));
                } else if (o.optString("category").equals("VEC")) {
                    c.put("vec", o.getDouble("obsrValue"));
                } else if (o.optString("category").equals("WSD")) {
                    c.put("wsd", o.getDouble("obsrValue"));
                }
            }
            JSONArray fcst = withFallback(key, "getUltraSrtFcst", KmaLogic.base(now, true), grid);
            String first = null;
            for (int i = 0; i < fcst.length(); i++) {
                JSONObject f = fcst.getJSONObject(i);
                String t = f.optString("fcstDate") + f.optString("fcstTime");
                if (first == null || t.compareTo(first) < 0) {
                    first = t;
                }
            }
            for (int i = 0; i < fcst.length(); i++) {
                JSONObject f = fcst.getJSONObject(i);
                if ((f.optString("fcstDate") + f.optString("fcstTime")).equals(first)
                        && f.optString("category").equals("SKY")) {
                    c.put("sky", f.optInt("fcstValue"));
                }
            }
        } catch (Exception e) {
            c.put("error", e instanceof IOException ? e.getMessage() : "응답 형식을 확인해 주세요");
        }
        return c;
    }

    private static JSONArray withFallback(
            String key, String operation, ZonedDateTime base, int[] grid) throws Exception {
        try {
            return retry(key, operation, base, grid);
        } catch (KmaRequest.Failure e) {
            if (!"03".equals(e.code)) {
                throw e;
            }
            return retry(key, operation, base.minusHours(1L), grid);
        }
    }

    /** One more try after a dropped connection; service errors are not retried. */
    private static JSONArray retry(String key, String operation, ZonedDateTime base, int[] grid)
            throws Exception {
        try {
            return WeatherRepository.request(key, operation, base, grid);
        } catch (KmaRequest.Failure e) {
            throw e;
        } catch (IOException e) {
            Thread.sleep(1500);
            return WeatherRepository.request(key, operation, base, grid);
        }
    }

    /** Icon name for a city entry. */
    static String icon(JSONObject c) {
        int pty = c.optInt("pty", 0);
        if (pty == 3 || pty == 7) {
            return "snow";
        }
        if (pty != 0) {
            return "rain";
        }
        return c.optInt("sky", 1) >= 3 ? "cloud" : "sun";
    }
}
