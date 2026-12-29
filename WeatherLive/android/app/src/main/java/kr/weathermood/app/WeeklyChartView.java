package kr.weathermood.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Weekly table: per day the date, morning and afternoon sky with rain chance, and high/low lines. */
final class WeeklyChartView extends View {
    private static final int TEXT = HourlyChartView.TEXT;
    private static final int MUTED = HourlyChartView.MUTED;
    private static final int RAIN = HourlyChartView.RAIN;
    private static final int HIGH = 0xFFF0D9A0;
    private static final int LOW = HourlyChartView.LINE;
    private static final String[] NAMES = {"월", "화", "수", "목", "금", "토", "일"};
    // Row tops in dp.
    private static final float DATE = 0,
            HALF = 30,
            ICON = 52,
            SKY = 92,
            POP = 118,
            GRAPH = 138,
            PCP = 240,
            REH = 276,
            WSD = 312,
            VEC = 348,
            END = 382;

    private final float d;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint divider = new Paint();
    private final Path path = new Path();
    private final List<WeeklyDays.Day> days = new ArrayList<>();
    private final List<WeatherIcon[]> icons = new ArrayList<>();
    private LocalDate today = LocalDate.now(KmaLogic.KST);
    private final boolean labels;
    private float columnWidth;

    /** Vertical dp unit (rows stretch to fill a taller card) and text/icon scale. */
    private float v;

    private float kt = 1f;
    private WeeklyChartView labelView;
    private WeeklyChartView source;
    private double top;
    private double bottom;

    WeeklyChartView(Context context) {
        this(context, false);
    }

    /** labels=true: only the row titles, in a narrow column on the left. */
    WeeklyChartView(Context context, boolean labels) {
        super(context);
        this.labels = labels;
        d = context.getResources().getDisplayMetrics().density;
        columnWidth = 104 * d;
        v = d;
        text.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.5f * d);
        divider.setColor(0x26FFFFFF);
        dot.setColor(-1);
    }

    void setDays(List<WeeklyDays.Day> list, LocalDate todayDate) {
        days.clear();
        days.addAll(list);
        today = todayDate;
        icons.clear();
        top = -Double.MAX_VALUE;
        bottom = Double.MAX_VALUE;
        int s = Math.round(32 * d);
        for (WeeklyDays.Day day : days) {
            icons.add(
                    new WeatherIcon[] {
                        new WeatherIcon(day.amIcon, s), new WeatherIcon(day.pmIcon, s)
                    });
            if (!Double.isNaN(day.max)) {
                top = Math.max(top, day.max);
                bottom = Math.min(bottom, day.max);
            }
            if (!Double.isNaN(day.min)) {
                top = Math.max(top, day.min);
                bottom = Math.min(bottom, day.min);
            }
        }
        requestLayout();
        invalidate();
    }

    /** Days share the visible width: about three and a half on screen, never narrower than 104dp. */
    void fit(int viewportWidth) {
        float w = Math.max(104 * d, viewportWidth / 3.5f);
        if (Math.abs(w - columnWidth) > 0.5f) {
            columnWidth = w;
            requestLayout();
            invalidate();
        }
    }

    /** The row-title view, drawn at this table's scale. */
    void setLabels(WeeklyChartView labels) {
        labelView = labels;
        labels.source = this;
    }

    private float scale() {
        return labels && source != null ? source.kt : kt;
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
        if (labels) {
            setMeasuredDimension(Math.round(58 * d), h);
            return;
        }
        kt = Math.max(0.85f, Math.min(ky, columnWidth / (104 * d)));
        setMeasuredDimension(Math.round(Math.max(1, days.size()) * columnWidth), h);
        if (labelView != null) {
            labelView.invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (labels) {
            float lx = 29 * d;
            float fit = 56 * d;
            draw(canvas, "강수확률", lx, (POP + 15) * v, HourlyChartView.LABEL, MUTED, fit);
            draw(
                    canvas,
                    "기온",
                    lx,
                    ((GRAPH + 30) + (PCP - 34)) / 2 * v,
                    HourlyChartView.LABEL,
                    MUTED,
                    fit);
            drawUnit(canvas, "강수량", "mm", lx, PCP, fit);
            draw(canvas, "습도", lx, (REH + 24) * v, HourlyChartView.LABEL, MUTED, fit);
            drawUnit(canvas, "풍속", "m/s", lx, WSD, fit);
            draw(canvas, "풍향", lx, (VEC + 24) * v, HourlyChartView.LABEL, MUTED, fit);
            return;
        }
        float cw = columnWidth;
        // From the first mid-term day on there is no amount, humidity or wind: one note instead of
        // dashes.
        int noDetail = days.size();
        while (noDetail > 0 && !hasDetail(days.get(noDetail - 1))) {
            noDetail--;
        }
        for (int i = 0; i < days.size(); i++) {
            WeeklyDays.Day day = days.get(i);
            float x0 = i * cw;
            float cx = x0 + cw / 2;
            if (i > 0) {
                canvas.drawLine(x0, 4 * d, x0, (i > noDetail ? PCP - 2 : END - 4) * v, divider);
            }
            canvas.drawLine(x0, (PCP - 2) * v, x0 + cw, (PCP - 2) * v, divider);
            long offset = day.date.toEpochDay() - today.toEpochDay();
            String label =
                    offset == 0
                            ? "오늘"
                            : offset == 1
                                    ? "내일"
                                    : day.date.getMonthValue() + "/" + day.date.getDayOfMonth();
            String name = NAMES[day.date.getDayOfWeek().getValue() - 1];
            int dayColor =
                    day.date.getDayOfWeek().getValue() == 7
                            ? 0xFFFF9A8A
                            : day.date.getDayOfWeek().getValue() == 6 ? 0xFF9AC4FF : TEXT;
            draw(canvas, label + " " + name, cx, (DATE + 20) * v, 16, dayColor);
            for (int half = 0; half < 2; half++) {
                float hx = x0 + cw * (half == 0 ? 0.27f : 0.73f);
                draw(canvas, half == 0 ? "오전" : "오후", hx, (HALF + 16) * v, 14, MUTED);
                WeatherIcon icon = icons.get(i)[half];
                int s = Math.round(36 * d * kt);
                int iconTop = Math.round((ICON + 18) * v - s / 2f);
                icon.setBounds(
                        Math.round(hx - s / 2f), iconTop, Math.round(hx + s / 2f), iconTop + s);
                icon.draw(canvas);
                String sky = half == 0 ? day.amText : day.pmText;
                drawSky(canvas, sky, hx, (SKY + 12) * v);
                int pop = half == 0 ? day.amPop : day.pmPop;
                draw(
                        canvas,
                        pop >= 0 ? pop + "%" : "",
                        hx,
                        (POP + 15) * v,
                        HourlyChartView.VALUE,
                        RAIN,
                        cw * 0.44f);
                boolean am = half == 0;
                if (i >= noDetail) {
                    continue;
                }
                draw(
                        canvas,
                        or(am ? day.amAmount : day.pmAmount),
                        hx,
                        (PCP + 24) * v,
                        HourlyChartView.VALUE,
                        TEXT,
                        cw * 0.44f);
                draw(
                        canvas,
                        or(am ? day.amHumidity : day.pmHumidity),
                        hx,
                        (REH + 24) * v,
                        HourlyChartView.VALUE,
                        TEXT,
                        cw * 0.44f);
                draw(
                        canvas,
                        or(am ? day.amWind : day.pmWind).replace("m/s", ""),
                        hx,
                        (WSD + 24) * v,
                        HourlyChartView.VALUE,
                        TEXT,
                        cw * 0.44f);
                draw(
                        canvas,
                        or(am ? day.amDirection : day.pmDirection),
                        hx,
                        (VEC + 24) * v,
                        HourlyChartView.VALUE,
                        TEXT,
                        cw * 0.44f);
            }
        }
        if (noDetail < days.size()) {
            drawNoDetail(canvas, noDetail * cw, days.size() * cw);
        }
        drawLine(canvas, true);
        drawLine(canvas, false);
    }

    private void drawLine(Canvas canvas, boolean high) {
        float cw = columnWidth;
        path.reset();
        boolean started = false;
        line.setColor(high ? HIGH : LOW);
        for (int i = 0; i < days.size(); i++) {
            double t = high ? days.get(i).max : days.get(i).min;
            if (Double.isNaN(t)) {
                continue;
            }
            float cx = i * cw + cw / 2;
            float y = y(t);
            if (!started) {
                path.moveTo(cx, y);
                started = true;
            } else {
                path.lineTo(cx, y);
            }
            canvas.drawCircle(cx, y, 3 * d, dot);
            draw(
                    canvas,
                    Math.round(t) + "°",
                    cx,
                    high ? y - 9 * d * kt : y + 24 * d * kt,
                    18,
                    high ? HIGH : LOW);
        }
        canvas.drawPath(path, line);
    }

    private float y(double t) {
        float hi = (GRAPH + 30) * v;
        float lo = (PCP - 34) * v;
        if (top - bottom < 0.5) {
            return (hi + lo) / 2;
        }
        return (float) (lo - (t - bottom) / (top - bottom) * (lo - hi));
    }

    /** A row title with its unit under it, so the values need no unit. */
    private void drawUnit(Canvas canvas, String name, String unit, float cx, float row, float fit) {
        draw(canvas, name, cx, (row + 16) * v, HourlyChartView.LABEL, MUTED, fit);
        draw(canvas, unit, cx, (row + 30) * v, HourlyChartView.UNIT, MUTED, fit);
    }

    private static boolean hasDetail(WeeklyDays.Day day) {
        return !or(day.amAmount).equals("-")
                || !or(day.pmAmount).equals("-")
                || !or(day.amHumidity).equals("-")
                || !or(day.pmHumidity).equals("-")
                || !or(day.amWind).equals("-")
                || !or(day.pmWind).equals("-");
    }

    /** The note over the detail rows of the mid-term days, at the start of their span. */
    private void drawNoDetail(Canvas canvas, float from, float to) {
        float width = to - from - 24 * d;
        String[] lines =
                width > 220 * d
                        ? new String[] {"중기예보에는", "강수량·습도·바람 정보가 없어요"}
                        : new String[] {"중기예보에는", "강수량·습도·", "바람 정보가 없어요"};
        float mid = (PCP + END) / 2f * v;
        float gap = 24 * d * kt;
        text.setTextAlign(Paint.Align.LEFT);
        for (int k = 0; k < lines.length; k++) {
            float y = mid + (k - (lines.length - 1) / 2f) * gap + 6 * d * kt;
            draw(canvas, lines[k], from + 14 * d, y, HourlyChartView.LABEL, MUTED, width);
        }
        text.setTextAlign(Paint.Align.CENTER);
    }

    /** "-" where the forecast gives nothing (the mid-term days). */
    private static String or(String s) {
        return s == null || s.isEmpty() ? "-" : s;
    }

    /** Sky text, split in two lines when long ("흐리고 한때 비"). */
    private void drawSky(Canvas canvas, String s, float x, float y) {
        if (s.length() <= 5) {
            draw(canvas, s, x, y, 14, TEXT);
            return;
        }
        int cut = s.indexOf(' ');
        if (cut < 0) {
            cut = s.length() / 2;
        }
        draw(canvas, s.substring(0, cut).trim(), x, y - 8 * d * kt, 13, TEXT);
        draw(canvas, s.substring(cut).trim(), x, y + 8 * d * kt, 13, TEXT);
    }

    /** As draw, but smaller when it would be wider than maxWidth (half a day's column). */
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
        canvas.drawText(s, x, y, text);
    }

    private void draw(Canvas canvas, String s, float x, float y, float sp, int color) {
        text.setTextSize(
                sp
                        * scale()
                        * Settings.textScale(Settings.get(getContext()))
                        * getResources().getDisplayMetrics().scaledDensity);
        text.setColor(color);
        canvas.drawText(s, x, y, text);
    }
}
