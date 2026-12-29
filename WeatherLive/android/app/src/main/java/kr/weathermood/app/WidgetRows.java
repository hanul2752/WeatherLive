package kr.weathermood.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Rows of seven hours or seven days for the scrolling widgets (drag up and down for the next row). */
final class WidgetRows {
    static final int PER_ROW = 7;

    /** Hourly rows cover two days from now. */
    static final int MAX_HOURS = 49;

    private static final int[] LABEL = {
        R.id.c0_label,
        R.id.c1_label,
        R.id.c2_label,
        R.id.c3_label,
        R.id.c4_label,
        R.id.c5_label,
        R.id.c6_label
    };
    private static final int[] ICON = {
        R.id.c0_icon,
        R.id.c1_icon,
        R.id.c2_icon,
        R.id.c3_icon,
        R.id.c4_icon,
        R.id.c5_icon,
        R.id.c6_icon
    };
    private static final int[] TEMP = {
        R.id.c0_temp,
        R.id.c1_temp,
        R.id.c2_temp,
        R.id.c3_temp,
        R.id.c4_temp,
        R.id.c5_temp,
        R.id.c6_temp
    };

    /** The day row's low and high, as large as fits the cell. */
    private static final float DAY_TEMP_SP = 18;

    private static final int[] POP = {
        R.id.c0_pop, R.id.c1_pop, R.id.c2_pop, R.id.c3_pop, R.id.c4_pop, R.id.c5_pop, R.id.c6_pop
    };

    /** Marks the percentage as the chance of rain (text-style umbrella, not the colour emoji). */
    static final String UMBRELLA = "\u2602\uFE0E";

    /** Wind mark shown instead of the rain chance when no rain is expected. */
    static final String WIND = "\u224B";

    private static final int RAIN = 0xFF8EC3F5;
    private static final int SOFT = 0xFFB9C6D3;
    private static final int GOLD = 0xFFE8D29A;
    private static final int COLD = 0xFF8EC3F5;
    private static final Map<String, Bitmap> ICONS = new HashMap<>();

    private WidgetRows() {}

    static String nowStamp() {
        ZonedDateTime n = Instant.now().atZone(KmaLogic.KST);
        return KmaLogic.date(n) + n.format(DateTimeFormatter.ofPattern("HH")) + "00";
    }

    /** Forecast hours from now (at most two days), six per row. */
    static List<JSONObject[]> hourRows(JSONObject forecast, String nowStamp) {
        List<JSONObject> hours = new ArrayList<>();
        JSONArray list = forecast == null ? null : forecast.optJSONArray("hours");
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject h = list.optJSONObject(i);
            if (h != null
                    && h.optString("t").compareTo(nowStamp) >= 0
                    && h.has("TMP")
                    && hours.size() < MAX_HOURS) {
                hours.add(h);
            }
        }
        List<JSONObject[]> rows = new ArrayList<>();
        for (int i = 0; i < hours.size(); i += PER_ROW) {
            // A short last row takes the last seven hours instead, so that every row is full.
            int from =
                    i + PER_ROW > hours.size() && i > 0 ? Math.max(0, hours.size() - PER_ROW) : i;
            rows.add(
                    hours.subList(from, Math.min(hours.size(), from + PER_ROW))
                            .toArray(new JSONObject[0]));
        }
        return rows;
    }

    static List<WeeklyDays.Day[]> dayRows(List<WeeklyDays.Day> days) {
        List<WeeklyDays.Day[]> rows = new ArrayList<>();
        for (int i = 0; days != null && i < days.size(); i += PER_ROW) {
            int from = i + PER_ROW > days.size() && i > 0 ? Math.max(0, days.size() - PER_ROW) : i;
            rows.add(
                    days.subList(from, Math.min(days.size(), from + PER_ROW))
                            .toArray(new WeeklyDays.Day[0]));
        }
        return rows;
    }

    /** "지금", "16시", "내일 0시", "모레 6시" (a day word on midnight and on each row's first cell). */
    static String hourLabel(String stamp, String nowStamp, boolean firstOfRow) {
        if (stamp.equals(nowStamp)) {
            return "지금";
        }
        LocalDate today =
                LocalDate.parse(nowStamp.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        LocalDate day = LocalDate.parse(stamp.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        int hour = Integer.parseInt(stamp.substring(8, 10));
        long diff = day.toEpochDay() - today.toEpochDay();
        String word =
                diff == 0 ? "" : diff == 1 ? "내일 " : diff == 2 ? "모레 " : day.getDayOfMonth() + "일 ";
        return (hour == 0 || firstOfRow ? word : "") + hour + "시";
    }

    /** "12/2 화" on the first cell of a row and on the 1st of a month, "3 수" otherwise. */
    static String dayLabel(LocalDate date, LocalDate today, boolean firstOfRow) {
        String dow = date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREA);
        if (date.equals(today)) {
            return "오늘";
        }
        return (firstOfRow || date.getDayOfMonth() == 1 ? date.getMonthValue() + "/" : "")
                + date.getDayOfMonth()
                + " "
                + dow;
    }

    static synchronized Bitmap icon(Context context, String name) {
        Bitmap b = ICONS.get(name);
        if (b == null) {
            int px = Math.round(28 * context.getResources().getDisplayMetrics().density);
            b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            WeatherIcon icon = new WeatherIcon(name, px);
            icon.setBounds(0, 0, px, px);
            icon.draw(new Canvas(b));
            ICONS.put(name, b);
        }
        return b;
    }

    /** The size (dp) for a line of the 12sp small text: capped like all widget text, and smaller if it is wider than the cell. */
    static float fitDp(Context context, String text, float cellDp) {
        return fitDp(context, text, cellDp, 12);
    }

    static float fitDp(Context context, String text, float cellDp, float sp) {
        float size = WidgetText.dp(context, sp);
        if (cellDp <= 0) {
            return size;
        }
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif-medium", android.graphics.Typeface.NORMAL));
        p.setTextSize(size);
        float w = p.measureText(text);
        float room = cellDp - 2;
        return w <= room ? size : Math.max(7, size * room / w);
    }

    private static RemoteViews rowViews(Context context, float pageDp, boolean withPop) {
        if (pageDp <= 0) {
            RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_row6);
            WidgetText.cap(context, v, R.layout.widget_row6);
            return v;
        }
        int layout = withPop ? R.layout.widget_row6_page : R.layout.widget_row6_short;
        RemoteViews v = new RemoteViews(context.getPackageName(), layout);
        WidgetText.cap(context, v, layout);
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            v.setViewLayoutHeight(R.id.row, pageDp, android.util.TypedValue.COMPLEX_UNIT_DIP);
        }
        return v;
    }

    private static void clearCell(RemoteViews v, int i) {
        v.setTextViewText(LABEL[i], "");
        v.setTextViewText(TEMP[i], "");
        v.setTextViewText(POP[i], "");
        v.setViewVisibility(ICON[i], View.INVISIBLE);
    }

    static RemoteViews hourRow(Context context, JSONObject[] row, String nowStamp) {
        return hourRow(context, row, nowStamp, 0);
    }

    static RemoteViews hourRow(Context context, JSONObject[] row, String nowStamp, float pageDp) {
        return hourRow(context, row, nowStamp, pageDp, false);
    }

    /**
     * pageDp > 0: each row fills the list exactly. withPop: the compact row with the rain chance (clock
     * widgets); otherwise the one-cell-high widget's row without it.
     */
    static RemoteViews hourRow(
            Context context, JSONObject[] row, String nowStamp, float pageDp, boolean withPop) {
        return hourRow(context, row, nowStamp, pageDp, withPop, 0);
    }

    /** cellDp: the width of one of the seven cells (0 if unknown); the rain amount shrinks to fit it. */
    static RemoteViews hourRow(
            Context context,
            JSONObject[] row,
            String nowStamp,
            float pageDp,
            boolean withPop,
            float cellDp) {
        RemoteViews v = rowViews(context, pageDp, withPop);
        for (int i = 0; i < PER_ROW; i++) {
            if (i >= row.length) {
                clearCell(v, i);
                continue;
            }
            JSONObject h = row[i];
            String t = h.optString("t");
            v.setTextViewText(LABEL[i], hourLabel(t, nowStamp, i == 0));
            v.setTextColor(LABEL[i], t.equals(nowStamp) ? GOLD : SOFT);
            v.setViewVisibility(ICON[i], View.VISIBLE);
            v.setImageViewBitmap(ICON[i], icon(context, ForecastRepository.icon(h)));
            String temp = Math.round(h.optDouble("TMP")) + "°";
            v.setTextViewText(TEMP[i], temp);
            if (cellDp > 0) {
                // Large, but never wider than its cell (as for "-12°" on a narrow screen).
                v.setTextViewTextSize(
                        TEMP[i],
                        android.util.TypedValue.COMPLEX_UNIT_DIP,
                        fitDp(context, temp, cellDp, pageDp > 0 && withPop ? 20 : 22));
            }
            // Only the temperature: the rest is in the app.
            v.setTextViewText(POP[i], "");
        }
        v.setOnClickFillInIntent(R.id.row, new Intent());
        return v;
    }

    /**
     * The largest size (dp) at which two lines of the day's temperatures fit under the label and the
     * icon in the row's height, with the phone's (capped) font size; never above the day size.
     */
    static float stackedDp(Context context, float pageDp, boolean withPop) {
        boolean page = pageDp > 0 && withPop;
        float rowDp = pageDp > 0 ? pageDp : 112;
        float top = page ? 0 : 4;
        float label = lineDp(WidgetText.dp(context, page ? 12 : 13));
        float icon = (page ? 26 : 30) + 2;
        float room = rowDp - top - label - icon - 3;
        float perSize = twoLineHeight(1);
        return Math.min(WidgetText.dp(context, DAY_TEMP_SP + 2), Math.max(7, room / perSize));
    }

    /** The largest size (dp) at which the wider of the two lines fits the cell. */
    static float widthDp(Context context, String lo, String hi, float cellDp) {
        return Math.min(
                fitDp(context, lo, cellDp, DAY_TEMP_SP + 2),
                fitDp(context, hi, cellDp, DAY_TEMP_SP + 2));
    }

    /** The height of one line of text this size, with the font's padding. */
    private static float lineDp(float size) {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif-medium", android.graphics.Typeface.NORMAL));
        p.setTextSize(size);
        android.graphics.Paint.FontMetrics m = p.getFontMetrics();
        return m.bottom - m.top;
    }

    /** The height of two lines of text this size, with the font's padding. */
    private static float twoLineHeight(float size) {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif-medium", android.graphics.Typeface.NORMAL));
        p.setTextSize(100);
        android.graphics.Paint.FontMetrics m = p.getFontMetrics();
        return size * ((m.descent - m.ascent) + (m.bottom - m.top)) / 100;
    }

    /** One temperature of a day: "-10°", or "-" when unknown. */
    private static String degrees(double t) {
        return Double.isNaN(t) ? "-" : Math.round(t) + "°";
    }

    static RemoteViews dayRow(Context context, WeeklyDays.Day[] row, LocalDate today) {
        return dayRow(context, row, today, 0);
    }

    static RemoteViews dayRow(
            Context context, WeeklyDays.Day[] row, LocalDate today, float pageDp) {
        return dayRow(context, row, today, pageDp, false);
    }

    /** See hourRow. */
    static RemoteViews dayRow(
            Context context, WeeklyDays.Day[] row, LocalDate today, float pageDp, boolean withPop) {
        return dayRow(context, row, today, pageDp, withPop, 0);
    }

    static RemoteViews dayRow(
            Context context,
            WeeklyDays.Day[] row,
            LocalDate today,
            float pageDp,
            boolean withPop,
            float cellDp) {
        RemoteViews v = rowViews(context, pageDp, withPop);
        // As large as fits every day of the row: on one line, or the high over the low when that is
        // larger. The whole row shares the lines and the size, so that the days line up.
        float oneLine = WidgetText.dp(context, DAY_TEMP_SP);
        float twoLines = stackedDp(context, pageDp, withPop);
        for (WeeklyDays.Day d : row) {
            String lo = degrees(d.min);
            String hi = degrees(d.max);
            oneLine = Math.min(oneLine, fitDp(context, hi + " " + lo, cellDp, DAY_TEMP_SP));
            twoLines = Math.min(twoLines, widthDp(context, lo, hi, cellDp));
        }
        boolean stacked = twoLines > oneLine * 1.1f;
        for (int i = 0; i < PER_ROW; i++) {
            if (i >= row.length) {
                clearCell(v, i);
                continue;
            }
            WeeklyDays.Day d = row[i];
            v.setTextViewText(LABEL[i], dayLabel(d.date, today, i == 0));
            v.setTextColor(LABEL[i], d.date.equals(today) ? GOLD : SOFT);
            v.setViewVisibility(ICON[i], View.VISIBLE);
            v.setImageViewBitmap(ICON[i], icon(context, d.pmIcon));
            // The high comes first, then the low in blue.
            SpannableStringBuilder sb = new SpannableStringBuilder(degrees(d.max));
            sb.append(stacked ? "\n" : " ");
            int low = sb.length();
            sb.append(degrees(d.min));
            sb.setSpan(new ForegroundColorSpan(COLD), low, sb.length(), 0);
            v.setInt(TEMP[i], "setMaxLines", stacked ? 2 : 1);
            v.setInt(TEMP[i], "setGravity", android.view.Gravity.CENTER_HORIZONTAL);
            v.setTextViewTextSize(
                    TEMP[i],
                    android.util.TypedValue.COMPLEX_UNIT_DIP,
                    stacked ? twoLines : oneLine);
            v.setTextViewText(TEMP[i], sb);
            // Only the temperatures: the rest is in the app.
            v.setTextViewText(POP[i], "");
        }
        v.setOnClickFillInIntent(R.id.row, new Intent());
        return v;
    }
}
