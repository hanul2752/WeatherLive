package kr.weathermood.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

/**
 * Fills the clock and detail widgets: every text is as large as its row of the card allows, whatever
 * size the card has. Sizes are in dp and do not follow the phone's font size, because the text
 * already takes all the room there is.
 */
final class WidgetFit {
    /** Space between the card's edge and its text. */
    static final float PAD_X = 13, PAD_Y = 7;

    /** Height of a line of text, and the depth of its baseline, for a text size of 1. */
    static final float LINE = 1.172f, BASE = 0.928f;

    /** Room left for the phone's own font being a little wider than measured. */
    private static final float SLACK = 0.96f;

    /** The least space between two texts on the same line. */
    private static final float GAP = 8;

    private static final float REFRESH = 34;

    private static final int TEXT = 0xFFEEF2F6;
    private static final int SOFT = 0xFFB9C6D3;
    private static final int COLD = 0xFF8EC3F5;

    /** The widest texts the clocks can show. */
    private static final String TIME = "00:00", DATE = "12월 30일 (수) 오전", LONG_DATE = "12월 30일 수요일";

    private WidgetFit() {}

    /**
     * 4×2 큰 시계: the clock beside the weather, the date beside the place, then the details. The two
     * lower lines are as large as the width allows and the clock takes the rest.
     */
    static void clockBig(Context app, RemoteViews v, WidgetRenderer.Data x, float w, float h) {
        float room = w - 2 * PAD_X;
        // The free space above the clock's digits serves as the upper margin.
        float inner = h - PAD_Y;
        boolean full = h >= 120 && w >= 230;
        float max = Math.min(22, h * 0.22f);

        // A narrow card has room for the date alone.
        String where = w >= 230 ? where(x) : "";
        float date = fit(LONG_DATE + where, room - GAP, max);
        size(v, R.id.big_date, date);
        text(v, R.id.big_place, where, date);

        v.setViewVisibility(R.id.big_facts, full ? View.VISIBLE : View.GONE);
        String high = x.range == null ? "" : "최고 " + high(x);
        String low = x.range == null ? "" : "최저 " + low(x);
        CharSequence feels = feels(x);
        CharSequence pop = pop(x);
        CharSequence pm = pm(x, false);
        float fact = full ? fit(high + low + feels + pop + pm, room - 4 * GAP, max) : 0;
        if (full) {
            text(v, R.id.big_high, high, fact);
            text(v, R.id.big_low, low, fact);
            text(v, R.id.big_feels, feels, fact);
            text(v, R.id.big_pop, pop, fact);
            text(v, R.id.big_pm, pm, fact);
        }

        String temp = temp(x.temp);
        float digits = width(TIME, 1, true);
        float weather = Math.max(1, width(temp, 1, true));
        float time =
                Math.min(
                        (inner - (date + fact) * LINE) / LINE,
                        (room - GAP) / (digits + 0.4f * weather));
        size(v, R.id.big_time, time);
        // The weather takes the width that the clock leaves: the icon over the temperature.
        float beside = Math.min(time * 0.5f, (room - digits * time - GAP) / weather);
        icon(app, v, R.id.big_icon, x.icon, Math.min(time * LINE - beside * LINE, beside * 1.5f));
        text(v, R.id.big_temp, temp, beside);
    }

    /**
     * 2×2 상세: five lines, each with one text at either edge. The small lines are as large as the
     * width allows and the temperature takes the rest.
     */
    static void detail(Context app, RemoteViews v, WidgetRenderer.Data x, float w, float h) {
        float room = w - 2 * PAD_X;
        float inner = h - 2 * PAD_Y - 4;
        boolean full = h >= 120;
        float max = Math.min(24, h * (full ? 0.105f : 0.22f));
        v.setViewVisibility(R.id.detail_top, full ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.detail_facts, full ? View.VISIBLE : View.GONE);

        String high = x.range == null ? "" : "최고 " + high(x);
        String low = x.range == null ? "" : "최저 " + low(x);
        float lines = pair(v, R.id.detail_high, high, R.id.detail_low, low, room, max);
        if (full) {
            lines += pair(v, R.id.detail_place, x.place, R.id.detail_sky, x.sky, room, max);
            CharSequence feels = feels(x);
            CharSequence humid = x.humidity < 0 ? "" : fact("습도", x.humidity + "%");
            CharSequence pop = pop(x);
            CharSequence pm = pm(x, false);
            // The two lines of details share one size.
            float fact =
                    Math.min(
                            fit("" + feels + humid, room - GAP, max),
                            fit("" + pop + pm, room - GAP, max));
            lines += pair(v, R.id.detail_feels, feels, R.id.detail_humid, humid, room, fact);
            lines += pair(v, R.id.detail_pop, pop, R.id.detail_pm, pm, room, fact);
        }

        String temp = temp(x.temp);
        float big = Math.min((inner - lines * LINE) / LINE, room / (width(temp, 1, true) + 1));
        text(v, R.id.detail_temp, temp, big);
        icon(app, v, R.id.detail_icon, x.icon, big * 0.95f);
    }

    /** The clock and the current weather over the date and the place (4×1, and above the rows). */
    static void now(Context app, RemoteViews v, WidgetRenderer.Data x, float w, float h) {
        float room = w - 2 * PAD_X;
        boolean wide = w >= 230;
        String temp = Double.isNaN(x.temp) ? "--°" : String.format(Locale.KOREA, "%.1f°", x.temp);
        String high = x.range == null || !wide ? "" : high(x);
        String low = x.range == null || !wide ? "" : low(x);
        SpannableStringBuilder where = new SpannableStringBuilder(wide ? x.place : "");
        CharSequence pm = wide ? pm(x, true) : "";
        if (where.length() > 0 && pm.length() > 0) {
            where.append("  ");
        }
        where.append(pm);
        // The lower line first, then the clock down to it.
        float line = fit(DATE + where, room - (wide ? GAP : 0), Math.min(20, h * 0.21f));
        // The clock's line has free space above the digits, which serves as the card's margin.
        float time =
                Math.min(
                        (h - PAD_Y - line * LINE) / (BASE + 0.07f),
                        room * (wide ? 0.42f : 0.46f) / width(TIME, 1, true));
        float free = h - PAD_Y - line * LINE - time * (BASE + 0.07f);
        // Only as much of the spare height above as also goes between the two lines.
        float top = Math.max(0, free * 0.45f);
        float d = app.getResources().getDisplayMetrics().density;
        v.setViewPadding(R.id.now_top, px(PAD_X, d), px(top, d), px(PAD_X, d), 0);
        size(v, R.id.clock_time, time);
        size(v, R.id.clock_date, line);
        text(v, R.id.now_place, where, line);
        // The weather shares what the clock leaves.
        v.setViewVisibility(R.id.now_refresh, wide ? View.VISIBLE : View.GONE);
        float left = room - width(TIME, time, true) - (wide ? REFRESH : 0) - 6;
        float big = time * 0.85f;
        float range = big * 0.48f;
        float need =
                big * 1.15f
                        + width(temp, big, true)
                        + Math.max(width(high, range, false), width(low, range, false))
                        + 9;
        float k = Math.min(1, left / need);
        icon(app, v, R.id.now_icon, x.icon, big * 1.1f * k);
        text(v, R.id.now_temp, temp, big * k);
        SpannableStringBuilder both = new SpannableStringBuilder(high);
        if (high.length() > 0) {
            both.append("\n").append(low);
            both.setSpan(new ForegroundColorSpan(COLD), high.length(), both.length(), 0);
        }
        text(v, R.id.now_range, both, range * k);
        v.setViewVisibility(R.id.now_range, both.length() > 0 ? View.VISIBLE : View.GONE);
    }

    static String temp(double t) {
        return Double.isNaN(t) ? "--°" : Math.round(t) + "°";
    }

    static String high(WidgetRenderer.Data x) {
        return temp(x.range.optDouble("TMX"));
    }

    static String low(WidgetRenderer.Data x) {
        return temp(x.range.optDouble("TMN"));
    }

    /** "가경동 맑음". */
    static String where(WidgetRenderer.Data x) {
        return x.sky.isEmpty() ? x.place : x.place + " " + x.sky;
    }

    /** The feels-like temperature, or the wind on the days that have none. */
    private static CharSequence feels(WidgetRenderer.Data x) {
        if (!Double.isNaN(x.feels)) {
            return fact("체감", temp(x.feels));
        }
        return Double.isNaN(x.wind)
                ? ""
                : fact("바람", String.format(Locale.KOREA, "%.1fm/s", x.wind));
    }

    private static CharSequence pop(WidgetRenderer.Data x) {
        return x.pop < 0 ? "" : fact("강수", x.pop + "%");
    }

    /** "초미세 좋음" in the grade's colour, with the measured value when asked for. */
    private static CharSequence pm(WidgetRenderer.Data x, boolean value) {
        if (x.pm25Grade < 0) {
            return "";
        }
        String grade = AirBarsView.GRADES[x.pm25Grade];
        SpannableStringBuilder s = new SpannableStringBuilder("초미세 ");
        s.setSpan(new ForegroundColorSpan(SOFT), 0, s.length(), 0);
        int from = s.length();
        s.append(grade);
        s.setSpan(new ForegroundColorSpan(AirBarsView.COLORS[x.pm25Grade]), from, s.length(), 0);
        if (value) {
            s.append(" ").append(x.pm25).append("㎍/㎥");
        }
        return s;
    }

    /** A soft label and its value. */
    private static CharSequence fact(String label, String value) {
        SpannableStringBuilder s = new SpannableStringBuilder(label).append(" ").append(value);
        s.setSpan(new ForegroundColorSpan(SOFT), 0, label.length(), 0);
        s.setSpan(new ForegroundColorSpan(TEXT), label.length(), s.length(), 0);
        return s;
    }

    /** Two texts on one line, as large as fits side by side and at most max; returns that size. */
    private static float pair(
            RemoteViews v,
            int leftId,
            CharSequence left,
            int rightId,
            CharSequence right,
            float room,
            float max) {
        float size = fit("" + left + right, room - GAP, max);
        text(v, leftId, left, size);
        text(v, rightId, right, size);
        return size;
    }

    private static void text(RemoteViews v, int id, CharSequence text, float size) {
        v.setTextViewText(id, text);
        size(v, id, size);
    }

    private static void size(RemoteViews v, int id, float size) {
        v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size);
    }

    /** The icon as a picture of exactly this size; its view takes the picture's size. */
    private static void icon(Context app, RemoteViews v, int id, String name, float size) {
        int px = Math.max(1, px(size, app.getResources().getDisplayMetrics().density));
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        b.setDensity(app.getResources().getDisplayMetrics().densityDpi);
        WeatherIcon icon = new WeatherIcon(name, px);
        icon.setBounds(0, 0, px, px);
        icon.draw(new Canvas(b));
        v.setImageViewBitmap(id, b);
    }

    private static int px(float dp, float density) {
        return Math.round(dp * density);
    }

    /** The largest text size up to max at which the text is no wider than the room. */
    static float fit(String text, float room, float max) {
        float w = width(text, max, false);
        return w <= room ? max : max * room / w;
    }

    /** The width of a text at this size, with some slack for other fonts. */
    static float width(String text, float size, boolean light) {
        Paint p = new Paint();
        p.setTypeface(
                light ? Typeface.create("sans-serif-light", Typeface.NORMAL) : Typeface.DEFAULT);
        p.setTextSize(100);
        return p.measureText(text) * size / 100 / SLACK;
    }
}
