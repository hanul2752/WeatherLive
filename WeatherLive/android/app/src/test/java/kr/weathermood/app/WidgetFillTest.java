package kr.weathermood.app;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextClock;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The widgets that fill their card (2x1, 2x2, the clock ones): nothing is cut off at the sizes of a
 * phone's cells. With FILL_DIR set, each one is also saved there as a PNG.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w749dp-h832dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetFillTest {
    /** Kind, width and height (dp): the cells of an unfolded Fold, then larger and smaller ones. */
    private static final int[][] CELLS = {
        {WidgetProvider.SMALL, 151, 72},
        {WidgetProvider.DETAIL, 151, 170},
        {WidgetProvider.CLOCK_NOW, 328, 72},
        {WidgetProvider.CLOCK_BIG, 328, 170},
        {WidgetProvider.CLOCK_HOURS, 328, 170},
        {WidgetProvider.SMALL, 170, 100},
        {WidgetProvider.DETAIL, 170, 210},
        {WidgetProvider.CLOCK_NOW, 360, 100},
        {WidgetProvider.CLOCK_BIG, 360, 210},
        {WidgetProvider.CLOCK_HOURS, 360, 210},
        {WidgetProvider.DETAIL, 151, 72},
        {WidgetProvider.CLOCK_NOW, 151, 72},
        {WidgetProvider.CLOCK_BIG, 151, 170},
        {WidgetProvider.CLOCK_BIG, 328, 72},
    };

    @Test
    public void coldDayFits() throws Exception {
        check("cold", -7.9f, -5, -8, 40, 0, "12", "가경동");
    }

    @Test
    public void mildDayFits() throws Exception {
        // Between 10 and 27 degrees there is no feels-like temperature.
        check("mild", 14.2f, 18, 7, 55, 20, "", "마포구");
    }

    @Test
    public void longestTextFits() throws Exception {
        check("long", -12.3f, -10, -18, 100, 100, "188", "신대방제1동");
    }

    @Test
    @Config(fontScale = 1.5f)
    public void largePhoneFontFits() throws Exception {
        check("font", -12.3f, -10, -18, 100, 100, "188", "신대방제1동");
    }

    private static void check(
            String name, float temp, int hi, int lo, int reh, int pop, String pm25, String place)
            throws Exception {
        Application app = seed(temp, hi, lo, reh, pop, pm25, place);
        WidgetRenderer r = new WidgetRenderer(app);
        float d = app.getResources().getDisplayMetrics().density;
        for (int[] cell : CELLS) {
            int w = Math.round(cell[1] * d);
            int h = Math.round(cell[2] * d);
            String label = name + "_" + cell[0] + "_" + cell[1] + "x" + cell[2];
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.eraseColor(0xFF4E8790);
            Canvas c = new Canvas(b);
            if (cell[0] == WidgetProvider.SMALL) {
                c.drawBitmap(r.render(WidgetRenderer.SMALL, w, h), 0, 0, null);
            } else {
                FrameLayout host = host(app, r, cell);
                host.draw(c);
                fits(label, host, host, w, h);
            }
            save(b, label);
        }
    }

    /** The widget laid out as on the home screen, its clocks at a fixed time. */
    private static FrameLayout host(Application app, WidgetRenderer r, int[] cell) {
        float d = app.getResources().getDisplayMetrics().density;
        Activity act = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(act);
        act.setContentView(host);
        ShadowLooper.idleMainLooper();
        host.addView(WidgetProvider.build(app, cell[0], 1, r, cell[1], cell[2]).apply(app, host));
        clock(host, R.id.clock_time, "10:08");
        clock(host, R.id.clock_date, "12월 26일 (토) 오전");
        clock(host, R.id.big_time, "10:08");
        clock(host, R.id.big_date, "12월 26일 토요일");
        ShadowLooper.idleMainLooper();
        int w = Math.round(cell[1] * d);
        int h = Math.round(cell[2] * d);
        host.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        host.layout(0, 0, w, h);
        return host;
    }

    private static void clock(View host, int id, String text) {
        TextClock v = host.findViewById(id);
        if (v != null) {
            v.setFormat12Hour("'" + text + "'");
            v.setFormat24Hour("'" + text + "'");
        }
    }

    /** Every shown text lies inside the card, whole. */
    private static void fits(String label, View v, FrameLayout host, int w, int h) {
        if (v.getVisibility() != View.VISIBLE) {
            return;
        }
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                fits(label, ((ViewGroup) v).getChildAt(i), host, w, h);
            }
            return;
        }
        if (!(v instanceof TextView) || ((TextView) v).length() == 0) {
            return;
        }
        TextView t = (TextView) v;
        String text = label + " '" + t.getText() + "'";
        Rect ink = new Rect();
        t.getPaint().getTextBounds(t.getText().toString(), 0, t.length(), ink);
        int[] at = new int[2];
        for (View p = t; p != host; p = (View) p.getParent()) {
            at[0] += p.getLeft();
            at[1] += p.getTop();
        }
        float line = t.getLayout().getLineMax(0);
        assertTrue(text + " is cut at the side", line <= t.getWidth() + 1);
        assertTrue(text + " starts outside", at[0] >= 0 && at[0] + line <= w + 1);
        int base = at[1] + t.getBaseline();
        if (t.getLineCount() == 1) {
            assertTrue(text + " is above the card", base + ink.top >= 0);
            assertTrue(text + " is below the card", base + ink.bottom <= h);
        }
    }

    private static Application seed(
            float temp, int hi, int lo, int reh, int pop, String pm25, String place)
            throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        ZonedDateTime now = Instant.now().atZone(KmaLogic.KST);
        JSONArray hours = new JSONArray();
        for (int i = 0; i < 24; i++) {
            ZonedDateTime t = now.plusHours(i);
            hours.put(
                    new JSONObject()
                            .put(
                                    "t",
                                    KmaLogic.date(t)
                                            + t.format(DateTimeFormatter.ofPattern("HH"))
                                            + "00")
                            .put("TMP", Math.round(temp))
                            .put("SKY", 1)
                            .put("PTY", 0)
                            .put("POP", pop)
                            .put("REH", reh)
                            .put("WSD", 2.1));
        }
        JSONObject today = new JSONObject().put("TMX", hi).put("TMN", lo);
        write(
                ForecastRepository.file(app),
                new JSONObject()
                        .put("fetchedAt", System.currentTimeMillis())
                        .put("hours", hours)
                        .put("days", new JSONObject().put(KmaLogic.date(now), today)));
        write(
                AirRepository.file(app),
                new JSONObject()
                        .put("fetchedAt", System.currentTimeMillis())
                        .put("air", new JSONObject().put("pm25Value", pm25)));
        Settings.get(app)
                .edit()
                .clear()
                .putFloat("lat", 36.63f)
                .putFloat("lon", 127.43f)
                .putString("placeName", place)
                .putFloat("placeLat", 36.63f)
                .putFloat("placeLon", 127.43f)
                .putLong("weatherAt", System.currentTimeMillis())
                .putFloat("observedTemp", temp)
                .putFloat("temp", temp)
                .putInt("code", 0)
                .putFloat("wind", 2.1f)
                .putBoolean("wallpaperEnabled", true)
                .commit();
        return app;
    }

    private static void write(File f, JSONObject o) throws Exception {
        Files.write(f.toPath(), o.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void save(Bitmap b, String name) throws Exception {
        String dir = System.getenv("FILL_DIR");
        if (dir == null) {
            return;
        }
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
