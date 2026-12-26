package kr.weathermood.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Hourly forecast table: one column per hour with date, time, icon, sky text,
 * a temperature line, precipitation chance and amount, humidity and wind.
 * With labels=true it draws only the fixed row titles on the left.
 */
final class HourlyChartView extends View {
    static final int TEXT = -1182470;
    static final int MUTED = -5983290;
    static final int RAIN = 0xFFE3C35A;
    static final int LINE = 0xFF9DB8E0;

    /** Text sizes (sp) shared with the weekly table: row titles, units under them, values. */
    static final float LABEL = 14, UNIT = 11, VALUE = 16;

    private static final String[] DAYS = {"월", "화", "수", "목", "금", "토", "일"};
    private static final String[] DIRS = {"북", "북동", "동", "남동", "남", "남서", "서", "북서"};
    // Row tops in dp.
    private static final float DATE = 0,
            TIME = 36,
            ICON = 70,
            SKY = 112,
            GRAPH = 138,
            POP = 214,
            PCP = 248,
            REH = 282,
            WSD = 316,
            VEC = 350,
            END = 382;

    private final boolean labels;
    private final float d;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint band = new Paint();
    private final Path path = new Path();
    private final List<JSONObject> hours = new ArrayList<>();
    private final List<WeatherIcon> icons = new ArrayList<>();
    private String today = "";
    private static final float MIN_COLUMN = 56;
    private float columnWidth;

    /** Vertical dp unit (rows stretch to fill a taller card) and text/icon scale. */
    private float v;

    private float kt = 1f;
    private HourlyChartView labelView;
    private HourlyChartView source;
    private float min;
    private float max;

    HourlyChartView(Context context, boolean labels) {
        super(context);
        this.labels = labels;
        this.d = context.getResources().getDisplayMetrics().density;
        this.columnWidth = 64 * d;
        this.v = d;
        text.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.5f * d);
        line.setColor(LINE);
        dot.setColor(-1);
        band.setColor(0x22FFFFFF);
    }

    static float height(float density) {
        return END * density;
    }

    /** Columns share the visible width: about five hours on screen, never narrower than MIN_COLUMN. */
    void fit(int viewportWidth) {
        float w = Math.max(MIN_COLUMN * d, viewportWidth / 5f);
        if (Math.abs(w - columnWidth) > 0.5f) {
            columnWidth = w;
            requestLayout();
            invalidate();
        }
    }

    /** The row-title view, redrawn at this table's scale. */
    void setLabels(HourlyChartView labels) {
        labelView = labels;
        labels.source = this;
    }

    void setHours(JSONArray all, String nowStamp, String todayDate) {
        hours.clear();
        icons.clear();
        today = todayDate;
        min = Float.MAX_VALUE;
        max = -Float.MAX_VALUE;
        for (int i = 0; all != null && i < all.length(); i++) {
            JSONObject h = all.optJSONObject(i);
            if (h == null || h.optString("t").compareTo(nowStamp) < 0 || !h.has("TMP")) {
                continue;
            }
            hours.add(h);
            float t = (float) h.optDouble("TMP");
            min = Math.min(min, t);
            max = Math.max(max, t);
            icons.add(new WeatherIcon(ForecastRepository.icon(h), Math.round(30 * d)));
        }
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int min = Math.round(END * d);
        int h =
                MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                        ? Math.max(min, MeasureSpec.getSize(heightSpec))
                        : min;
        float ky = Math.min(1.6f, h / (END * d));
        v = d * ky;
        kt = labels ? 1f : Math.max(0.85f, Math.min(ky, columnWidth / (64 * d)));
        int w = labels ? Math.round(60 * d) : Math.round(Math.max(1, hours.size()) * columnWidth);
        setMeasuredDimension(w, h);
        if (labelView != null) {
            labelView.invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (labels) {
            drawLabels(canvas);
            return;
        }
        float cw = columnWidth;
        for (int i = 0; i < hours.size(); i++) {
            canvas.drawRect(i * cw + 2 * d, POP * v, (i + 1) * cw - 2 * d, (END - 2) * v, band);
        }
        path.reset();
        for (int i = 0; i < hours.size(); i++) {
            JSONObject h = hours.get(i);
            float cx = i * cw + cw / 2;
            String stamp = h.optString("t");
            String date = stamp.substring(0, 8);
            if (i == 0 || !date.equals(hours.get(i - 1).optString("t").substring(0, 8))) {
                drawDate(canvas, cx, date);
            }
            float fit = cw - 6 * d;
            draw(canvas, stamp.substring(8, 10), cx, (TIME + 24) * v, 22, TEXT, fit);
            WeatherIcon icon = icons.get(i);
            int s = Math.round(38 * d * kt);
            int iconTop = Math.round((ICON + 19) * v - s / 2f);
            icon.setBounds(Math.round(cx - s / 2f), iconTop, Math.round(cx + s / 2f), iconTop + s);
            icon.draw(canvas);
            draw(canvas, ForecastRepository.describe(h), cx, (SKY + 18) * v, VALUE, TEXT, fit);
            float y = tempY((float) h.optDouble("TMP"));
            if (i == 0) {
                path.moveTo(cx, y);
            } else {
                path.lineTo(cx, y);
            }
            draw(canvas, Math.round(h.optDouble("TMP")) + "°", cx, y - 8 * d * kt, 18, LINE, fit);
            draw(canvas, h.optInt("POP") + "%", cx, (POP + 23) * v, VALUE, RAIN, fit);
            draw(canvas, amount(h.optString("PCP")), cx, (PCP + 23) * v, VALUE, TEXT, fit);
            draw(
                    canvas,
                    h.has("REH") ? h.optInt("REH") + "%" : "-",
                    cx,
                    (REH + 23) * v,
                    VALUE,
                    TEXT,
                    fit);
            draw(
                    canvas,
                    h.has("WSD") ? String.format(Locale.KOREA, "%.1f", h.optDouble("WSD")) : "-",
                    cx,
                    (WSD + 23) * v,
                    VALUE,
                    TEXT,
                    fit);
            draw(
                    canvas,
                    h.has("VEC") ? direction(h.optDouble("VEC")) : "-",
                    cx,
                    (VEC + 23) * v,
                    VALUE,
                    TEXT,
                    fit);
        }
        canvas.drawPath(path, line);
        for (int i = 0; i < hours.size(); i++) {
            canvas.drawCircle(
                    i * cw + cw / 2, tempY((float) hours.get(i).optDouble("TMP")), 3 * d, dot);
        }
    }

    private void drawLabels(Canvas canvas) {
        float cx = 30 * d;
        float fit = 58 * d;
        draw(canvas, "날짜", cx, (DATE + 26) * v, LABEL, MUTED, fit);
        draw(canvas, "시간", cx, (TIME + 21) * v, LABEL, MUTED, fit);
        draw(canvas, "날씨", cx, (ICON + 24) * v, LABEL, MUTED, fit);
        draw(canvas, "기온", cx, (GRAPH + POP) / 2 * v, LABEL, MUTED, fit);
        draw(canvas, "강수확률", cx, (POP + 23) * v, LABEL, MUTED, fit);
        drawUnit(canvas, "강수량", "mm", cx, PCP, fit);
        draw(canvas, "습도", cx, (REH + 23) * v, LABEL, MUTED, fit);
        drawUnit(canvas, "풍속", "m/s", cx, WSD, fit);
        draw(canvas, "풍향", cx, (VEC + 23) * v, LABEL, MUTED, fit);
    }

    /** A row title with its unit under it, so the values need no unit. */
    private void drawUnit(Canvas canvas, String name, String unit, float cx, float row, float fit) {
        draw(canvas, name, cx, (row + 15) * v, LABEL, MUTED, fit);
        draw(canvas, unit, cx, (row + 29) * v, UNIT, MUTED, fit);
    }

    private void drawDate(Canvas canvas, float cx, String date) {
        LocalDate day = LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
        String name = DAYS[day.getDayOfWeek().getValue() - 1];
        String when =
                date.equals(today)
                        ? "오늘"
                        : date.equals(
                                        LocalDate.parse(today, DateTimeFormatter.BASIC_ISO_DATE)
                                                .plusDays(1)
                                                .format(DateTimeFormatter.BASIC_ISO_DATE))
                                ? "내일"
                                : "";
        draw(canvas, "(" + name + ") " + when, cx, (DATE + 13) * v, 11, MUTED, false);
        draw(
                canvas,
                day.getMonthValue() + "/" + day.getDayOfMonth(),
                cx,
                (DATE + 30) * v,
                14,
                TEXT,
                false);
    }

    private float tempY(float t) {
        float top = (GRAPH + 30) * v;
        float bottom = (POP - 12) * v;
        if (max - min < 0.5f) {
            return (top + bottom) / 2;
        }
        return bottom - (t - min) / (max - min) * (bottom - top);
    }

    /** Text scale: the table's own, or for the row titles the table's they belong to. */
    private float scale() {
        return labels && source != null ? source.kt : kt;
    }

    /** Draws s at sp, smaller when it would be wider than maxWidth. */
    private void draw(
            Canvas canvas, String s, float x, float y, float sp, int color, float maxWidth) {
        text.setTextSize(
                sp
                        * scale()
                        * Settings.textScale(Settings.get(getContext()))
                        * getResources().getDisplayMetrics().scaledDensity);
        float w = text.measureText(s);
        if (w > maxWidth) {
            text.setTextSize(text.getTextSize() * maxWidth / w);
        }
        text.setColor(color);
        text.setTypeface(Typeface.DEFAULT);
        canvas.drawText(s, x, y, text);
    }

    private void draw(
            Canvas canvas, String s, float x, float y, float sp, int color, boolean bold) {
        text.setTextSize(
                sp
                        * scale()
                        * Settings.textScale(Settings.get(getContext()))
                        * getResources().getDisplayMetrics().scaledDensity);
        text.setColor(color);
        text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        canvas.drawText(s, x, y, text);
    }

    /** Hour amount without the unit (the row title says mm): "강수없음" -> "0", "1mm 미만" -> "1↓", "2.0mm" -> "2", "30.0~50.0mm" -> "30~50", "50.0mm 이상" -> "50↑". */
    static String amount(String pcp) {
        if (pcp == null || pcp.isEmpty() || pcp.contains("없음")) {
            return "0";
        }
        String v = pcp.replace("mm", "").replace(" ", "").replace(".0", "");
        return v.replace("미만", "↓").replace("이상", "↑");
    }

    static String direction(double degrees) {
        int index = (int) Math.floor(((degrees % 360 + 360) % 360 + 22.5d) / 45.0d) % 8;
        return DIRS[index];
    }
}
