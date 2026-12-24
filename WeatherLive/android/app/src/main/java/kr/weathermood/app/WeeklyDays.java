package kr.weathermood.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Joins the short-term (first days) and mid-term (up to day 10) forecasts into one row per day. */
final class WeeklyDays {
    static final class Day {
        LocalDate date;
        String amText = "";
        String pmText = "";
        String amIcon = "cloud";
        String pmIcon = "cloud";
        int amPop = -1;
        int pmPop = -1;
        double max = Double.NaN;
        double min = Double.NaN;
        // From the hourly short-term forecast only (the mid-term one has none): "" when unknown.
        String amAmount = "";
        String pmAmount = "";
        String amHumidity = "";
        String pmHumidity = "";
        String amWind = "";
        String pmWind = "";
        String amDirection = "";
        String pmDirection = "";
    }

    private WeeklyDays() {}

    static List<Day> build(JSONObject shortTerm, JSONObject midTerm, LocalDate today) {
        List<Day> days = new ArrayList<>();
        for (int n = 0; n <= 10; n++) {
            LocalDate date = today.plusDays(n);
            Day d = fromShort(shortTerm, date);
            if (d == null) {
                d = fromMid(midTerm, date);
            }
            if (d != null) {
                days.add(d);
            }
        }
        return days;
    }

    private static Day fromShort(JSONObject f, LocalDate date) {
        if (f == null) {
            return null;
        }
        String key = date.format(DateTimeFormatter.BASIC_ISO_DATE);
        JSONArray hours = f.optJSONArray("hours");
        JSONObject am = null;
        JSONObject pm = null;
        int amPop = -1;
        int pmPop = -1;
        double hi = -Double.MAX_VALUE;
        double lo = Double.MAX_VALUE;
        int count = 0;
        for (int i = 0; hours != null && i < hours.length(); i++) {
            JSONObject h = hours.optJSONObject(i);
            if (h == null || !h.optString("t").startsWith(key)) {
                continue;
            }
            count++;
            int hour = Integer.parseInt(h.optString("t").substring(8, 10));
            if (h.has("TMP")) {
                hi = Math.max(hi, h.optDouble("TMP"));
                lo = Math.min(lo, h.optDouble("TMP"));
            }
            if (hour < 12) {
                amPop = Math.max(amPop, h.optInt("POP", -1));
                if (am == null
                        || Math.abs(hour - 9)
                                < Math.abs(
                                        Integer.parseInt(am.optString("t").substring(8, 10)) - 9)) {
                    am = h;
                }
            } else {
                pmPop = Math.max(pmPop, h.optInt("POP", -1));
                if (pm == null
                        || Math.abs(hour - 15)
                                < Math.abs(
                                        Integer.parseInt(pm.optString("t").substring(8, 10))
                                                - 15)) {
                    pm = h;
                }
            }
        }
        // Use the short-term data only for days it covers well: hourly for the first days,
        // three-hourly (8 a day) further out, but not a few hours of a last day.
        if (count < 6 || am == null || pm == null) {
            return null;
        }
        Day d = new Day();
        d.date = date;
        if (am != null) {
            d.amText = ForecastRepository.describe(am);
            d.amIcon = ForecastRepository.icon(am);
            d.amPop = amPop;
        } else {
            d.amText = "-";
        }
        d.pmText = ForecastRepository.describe(pm);
        d.pmIcon = ForecastRepository.icon(pm);
        d.pmPop = pmPop;
        String[] amRest = half(hours, key, true);
        String[] pmRest = half(hours, key, false);
        d.amAmount = amRest[0];
        d.amHumidity = amRest[1];
        d.amWind = amRest[2];
        d.amDirection = amRest[3];
        d.pmAmount = pmRest[0];
        d.pmHumidity = pmRest[1];
        d.pmWind = pmRest[2];
        d.pmDirection = pmRest[3];
        JSONObject day =
                f.optJSONObject("days") != null ? f.optJSONObject("days").optJSONObject(key) : null;
        d.max =
                day != null && day.has("TMX")
                        ? day.optDouble("TMX")
                        : (hi == -Double.MAX_VALUE ? Double.NaN : hi);
        d.min =
                day != null && day.has("TMN")
                        ? day.optDouble("TMN")
                        : (lo == Double.MAX_VALUE ? Double.NaN : lo);
        return d;
    }

    /**
     * The morning's (or afternoon's) rain total, mean humidity, mean wind speed and the way the wind
     * mostly blows (the mean of its directions, weighted by speed).
     */
    static String[] half(JSONArray hours, String key, boolean morning) {
        JSONArray part = new JSONArray();
        double reh = 0;
        int rehCount = 0;
        double wsd = 0;
        int wsdCount = 0;
        double east = 0;
        double north = 0;
        for (int i = 0; hours != null && i < hours.length(); i++) {
            JSONObject h = hours.optJSONObject(i);
            if (h == null || !h.optString("t").startsWith(key)) {
                continue;
            }
            int hour = Integer.parseInt(h.optString("t").substring(8, 10));
            if ((hour < 12) != morning) {
                continue;
            }
            part.put(h);
            if (h.has("REH")) {
                reh += h.optDouble("REH");
                rehCount++;
            }
            if (h.has("WSD")) {
                double speed = h.optDouble("WSD");
                wsd += speed;
                wsdCount++;
                if (h.has("VEC")) {
                    double a = Math.toRadians(h.optDouble("VEC"));
                    east += speed * Math.sin(a);
                    north += speed * Math.cos(a);
                }
            }
        }
        if (part.length() == 0) {
            return new String[] {"", "", "", ""};
        }
        String total = TodayLogic.dayTotal(part, key);
        String amount =
                total.equals("강수 없음")
                        ? "0"
                        : total.equals("1mm 미만") ? "1↓" : total.replace("약 ", "").replace("mm", "");
        String humidity = rehCount > 0 ? Math.round(reh / rehCount) + "%" : "";
        String wind =
                wsdCount > 0
                        ? String.format(java.util.Locale.KOREA, "%.1fm/s", wsd / wsdCount)
                        : "";
        String direction =
                east != 0 || north != 0
                        ? HourlyChartView.direction(Math.toDegrees(Math.atan2(east, north)))
                        : "";
        return new String[] {amount, humidity, wind, direction};
    }

    private static Day fromMid(JSONObject w, LocalDate date) {
        if (w == null || w.optString("tmFc").length() < 8) {
            return null;
        }
        LocalDate issued =
                LocalDate.parse(
                        w.optString("tmFc").substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        int n = (int) (date.toEpochDay() - issued.toEpochDay());
        JSONObject land = w.optJSONObject("land");
        JSONObject ta = w.optJSONObject("ta");
        if (land == null || ta == null || n < 3 || n > 10) {
            return null;
        }
        Day d = new Day();
        d.date = date;
        if (land.has("wf" + n + "Am")) {
            d.amText = land.optString("wf" + n + "Am");
            d.pmText = land.optString("wf" + n + "Pm");
            d.amPop = land.optInt("rnSt" + n + "Am", -1);
            d.pmPop = land.optInt("rnSt" + n + "Pm", -1);
        } else if (land.has("wf" + n)) {
            d.amText = land.optString("wf" + n);
            d.pmText = d.amText;
            d.amPop = land.optInt("rnSt" + n, -1);
            d.pmPop = d.amPop;
        } else {
            return null;
        }
        d.amIcon = WeeklyRepository.icon(d.amText);
        d.pmIcon = WeeklyRepository.icon(d.pmText);
        d.max = ta.has("taMax" + n) ? ta.optDouble("taMax" + n) : Double.NaN;
        d.min = ta.has("taMin" + n) ? ta.optDouble("taMin" + n) : Double.NaN;
        return d;
    }
}
