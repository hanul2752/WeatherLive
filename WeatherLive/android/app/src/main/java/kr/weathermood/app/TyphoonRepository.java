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
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Typhoons now active, from the KMA typhoon service (기상청_태풍정보 조회서비스, getTyphoonInfo): the
 * latest bulletin of each typhoon announced in the last day. Empty most of the year.
 */
final class TyphoonRepository {
    private static final String URL =
            "https://apis.data.go.kr/1360000/TyphoonInfoService/getTyphoonInfo";
    private static final long REFRESH_MS = 30 * 60 * 1000L;

    /** A typhoon with no bulletin for this long is taken to be over. */
    private static final long ACTIVE_MS = 24 * 60 * 60 * 1000L;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final AtomicBoolean busy = new AtomicBoolean();

    private TyphoonRepository() {}

    static File file(Context context) {
        return new File(context.getFilesDir(), "typhoon.json");
    }

    /** {"fetchedAt", "list": [typhoon...]} or {"fetchedAt", "error"}; null before the first try. */
    static JSONObject load(Context context) {
        try {
            return new JSONObject(
                    new String(Files.readAllBytes(file(context).toPath()), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            return null;
        }
    }

    /** The typhoons now active (never null; empty when none or not loaded). */
    static JSONArray active(Context context) {
        JSONObject data = load(context);
        JSONArray list = data == null ? null : data.optJSONArray("list");
        JSONArray out = new JSONArray();
        long now = System.currentTimeMillis();
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject t = list.optJSONObject(i);
            if (t != null && now - millis(t.optString("tmFc")) < ACTIVE_MS) {
                out.put(t);
            }
        }
        return out;
    }

    static void refresh(Context context, boolean force) {
        Context app = context.getApplicationContext();
        SharedPreferences prefs = Settings.get(app);
        JSONObject current = load(app);
        long age =
                current == null
                        ? Long.MAX_VALUE
                        : System.currentTimeMillis() - current.optLong("fetchedAt");
        if (!force && current != null && age < (current.has("error") ? 60 * 1000L : REFRESH_MS)) {
            return;
        }
        String key = ApiKeys.key(prefs, ApiKeys.TYPHOON);
        if (key.isEmpty() || !busy.compareAndSet(false, true)) {
            return;
        }
        new Thread(
                        () -> {
                            try {
                                JSONObject out =
                                        new JSONObject()
                                                .put("fetchedAt", System.currentTimeMillis());
                                try {
                                    out.put("list", fetch(key, Instant.now()));
                                } catch (IOException | JSONException e) {
                                    out.put(
                                            "error",
                                            e instanceof IOException && e.getMessage() != null
                                                    ? e.getMessage()
                                                    : "태풍 응답 형식을 확인해 주세요");
                                    ExtrasRepository.keep(
                                            current, out, "list", ExtrasRepository.KEEP_MS);
                                }
                                File f = file(app);
                                File tmp = new File(f.getPath() + ".tmp");
                                try (FileOutputStream stream = new FileOutputStream(tmp)) {
                                    stream.write(out.toString().getBytes(StandardCharsets.UTF_8));
                                }
                                tmp.renameTo(f);
                            } catch (IOException | JSONException e) {
                                // Keep the previous data.
                            } finally {
                                prefs.edit()
                                        .putLong("typhoonAt", System.currentTimeMillis())
                                        .apply();
                                busy.set(false);
                            }
                        },
                        "typhoon")
                .start();
    }

    /** Bulletins of the last two days, the latest per typhoon. */
    static JSONArray fetch(String key, Instant now) throws IOException, JSONException {
        ZonedDateTime k = now.atZone(KmaLogic.KST);
        String body =
                ExtrasRepository.get(
                        URL
                                + "?serviceKey="
                                + ExtrasRepository.enc(key)
                                + "&pageNo=1&numOfRows=100&dataType=JSON&fromTmFc="
                                + k.minusDays(1).format(DAY)
                                + "&toTmFc="
                                + k.format(DAY));
        return parse(body);
    }

    static JSONArray parse(String body) throws IOException, JSONException {
        JSONArray items;
        try {
            items = AirRepository.items(body, 200, "태풍");
        } catch (KmaRequest.Failure e) {
            // "03": no bulletin in the period, that is, no typhoon.
            if ("03".equals(e.code)) {
                return new JSONArray();
            }
            throw e;
        }
        Map<String, JSONObject> latest = new LinkedHashMap<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) {
                continue;
            }
            String seq = it.optString("typSeq", it.optString("typName"));
            JSONObject seen = latest.get(seq);
            if (seen == null || it.optString("tmFc").compareTo(seen.optString("tmFc")) > 0) {
                latest.put(seq, it);
            }
        }
        JSONArray out = new JSONArray();
        for (JSONObject it : latest.values()) {
            out.put(
                    new JSONObject()
                            .put("seq", it.optString("typSeq"))
                            .put("name", it.optString("typName").trim())
                            .put("en", it.optString("typEn").trim())
                            .put("tmFc", it.optString("tmFc"))
                            .put("tm", it.optString("typTm"))
                            .put("lat", it.optDouble("typLat", Double.NaN))
                            .put("lon", it.optDouble("typLon", Double.NaN))
                            .put("loc", it.optString("typLoc").trim())
                            .put("dir", it.optString("typDir").trim())
                            .put("sp", it.optString("typSp").trim())
                            .put("ps", it.optString("typPs").trim())
                            .put("ws", it.optString("typWs").trim())
                            .put("r15", it.optString("typ15").trim())
                            .put("r25", it.optString("typ25").trim())
                            .put("rem", it.optString("rem").trim())
                            .put("img", it.optString("img").trim()));
        }
        return out;
    }

    static long millis(String tmFc) {
        try {
            String s = tmFc.length() >= 12 ? tmFc.substring(0, 12) : tmFc;
            return LocalDateTime.parse(s, STAMP).atZone(KmaLogic.KST).toInstant().toEpochMilli();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static final String[] DIRS = {
        "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW",
        "NNW"
    };
    private static final String[] KO = {
        "북", "북북동", "북동", "동북동", "동", "동남동", "남동", "남남동", "남", "남남서", "남서", "서남서", "서", "서북서", "북서",
        "북북서"
    };

    /** "NNW" -> "북북서" (as given when unknown). */
    static String direction(String dir) {
        for (int i = 0; i < DIRS.length; i++) {
            if (DIRS[i].equalsIgnoreCase(dir)) {
                return KO[i];
            }
        }
        return dir;
    }

    /** Great-circle distance in km. */
    static double km(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1);
        double p2 = Math.toRadians(lat2);
        double dp = p2 - p1;
        double dl = Math.toRadians(lon2 - lon1);
        double a =
                Math.sin(dp / 2) * Math.sin(dp / 2)
                        + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** "제5호 태풍 '하이선'". */
    static String title(JSONObject t) {
        String seq = t.optString("seq");
        String name = t.optString("name");
        return (seq.isEmpty() ? "" : "제" + seq + "호 ")
                + "태풍"
                + (name.isEmpty() ? "" : " '" + name + "'");
    }

    /** One line: "북북서진 20km/h · 최대풍속 35m/s · 청주시에서 약 850km" (where: the place's name). */
    static String line(JSONObject t, double lat, double lon, String where) {
        StringBuilder sb = new StringBuilder();
        String dir = direction(t.optString("dir"));
        if (!dir.isEmpty()) {
            sb.append(dir).append("진");
            if (!t.optString("sp").isEmpty() && !t.optString("sp").equals("0")) {
                sb.append(" ").append(t.optString("sp")).append("km/h");
            }
        }
        if (!t.optString("ws").isEmpty()) {
            sb.append(sb.length() > 0 ? " · " : "")
                    .append("최대풍속 ")
                    .append(t.optString("ws"))
                    .append("m/s");
        }
        double tl = t.optDouble("lat", Double.NaN);
        double tn = t.optDouble("lon", Double.NaN);
        if (!Double.isNaN(tl) && !Double.isNaN(tn) && !Double.isNaN(lat) && !Double.isNaN(lon)) {
            sb.append(sb.length() > 0 ? " · " : "")
                    .append(
                            String.format(
                                    java.util.Locale.KOREA,
                                    "%s에서 약 %,dkm",
                                    where,
                                    Math.round(km(lat, lon, tl, tn) / 10) * 10));
        }
        return sb.toString();
    }

    /** All the bulletin says, for the details dialog. */
    static String details(JSONObject t, double lat, double lon, String where) {
        StringBuilder sb = new StringBuilder();
        if (!t.optString("en").isEmpty()) {
            sb.append("영문 이름 ").append(t.optString("en")).append("\n");
        }
        if (!t.optString("loc").isEmpty()) {
            sb.append("위치 ").append(t.optString("loc")).append("\n");
        }
        if (!Double.isNaN(t.optDouble("lat", Double.NaN))) {
            sb.append(
                    String.format(
                            java.util.Locale.KOREA,
                            "중심 북위 %.1f° 동경 %.1f°\n",
                            t.optDouble("lat"),
                            t.optDouble("lon")));
        }
        String l = line(t, lat, lon, where);
        if (!l.isEmpty()) {
            sb.append(l.replace(" · ", "\n")).append("\n");
        }
        if (!t.optString("ps").isEmpty()) {
            sb.append("중심기압 ").append(t.optString("ps")).append("hPa\n");
        }
        if (!t.optString("r15").isEmpty() && !t.optString("r15").equals("0")) {
            sb.append("강풍반경(초속 15m 이상) ").append(t.optString("r15")).append("km\n");
        }
        if (!t.optString("r25").isEmpty() && !t.optString("r25").equals("0")) {
            sb.append("폭풍반경(초속 25m 이상) ").append(t.optString("r25")).append("km\n");
        }
        String rem = ExtrasRepository.clean(t.optString("rem"));
        if (!rem.isEmpty()) {
            sb.append("\n").append(rem).append("\n");
        }
        sb.append("\n")
                .append(
                        ExtrasRepository.issued(
                                t.optString("tmFc").length() >= 12
                                        ? t.optString("tmFc").substring(0, 12)
                                        : t.optString("tmFc")))
                .append(" · 기상청 태풍정보");
        return sb.toString();
    }
}
