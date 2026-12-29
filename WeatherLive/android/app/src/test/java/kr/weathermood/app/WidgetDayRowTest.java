package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;

/** The widget's day row in a cold week: every day on as many lines, at the same height and size. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetDayRowTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final int[][] COLD = {
        {-6, 5}, {-10, -5}, {-10, 0}, {-2, 6}, {-4, 2}, {-5, 3}, {-7, 2}
    };
    private static final int[][] COLDEST = {
        {-6, 5}, {-20, -12}, {-10, 0}, {-2, 6}, {-4, 2}, {-5, 3}, {-7, 2}
    };
    private static final int[][] MILD = {{6, 9}, {5, 8}, {4, 9}, {3, 8}, {2, 7}, {1, 6}, {0, 5}};
    private static final int[] TEMP = {
        R.id.c0_temp,
        R.id.c1_temp,
        R.id.c2_temp,
        R.id.c3_temp,
        R.id.c4_temp,
        R.id.c5_temp,
        R.id.c6_temp
    };

    private static WeeklyDays.Day[] week(int[][] temps) {
        WeeklyDays.Day[] row = new WeeklyDays.Day[temps.length];
        for (int i = 0; i < row.length; i++) {
            row[i] = new WeeklyDays.Day();
            row[i].date = TODAY.plusDays(i);
            row[i].pmIcon = i == 0 || i == 2 || i == 3 ? "cloud" : "sun";
            row[i].min = temps[i][0];
            row[i].max = temps[i][1];
        }
        return row;
    }

    /** The row laid out in a widget this wide (dp), with rows this high; clock: under the clock. */
    private static View layOut(int[][] temps, int widthDp, int pageDp, boolean clock) {
        Application app = RuntimeEnvironment.getApplication();
        float density = app.getResources().getDisplayMetrics().density;
        FrameLayout host = new FrameLayout(app);
        View row =
                WidgetRows.dayRow(
                                app, week(temps), TODAY, pageDp, clock, (widthDp - 24) / 7f)
                        .apply(app, host);
        row.measure(
                View.MeasureSpec.makeMeasureSpec(
                        Math.round(widthDp * density), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(
                        Math.round(pageDp * density), View.MeasureSpec.EXACTLY));
        row.layout(0, 0, row.getMeasuredWidth(), row.getMeasuredHeight());
        return row;
    }

    private static void check(int[][] temps, int widthDp, int pageDp, boolean clock) {
        View row = layOut(temps, widthDp, pageDp, clock);
        TextView first = row.findViewById(TEMP[0]);
        for (int id : TEMP) {
            TextView t = row.findViewById(id);
            String what = t.getText() + " at " + widthDp + "dp";
            assertEquals(what, first.getLineCount(), t.getLineCount());
            assertEquals(what, first.getTop(), t.getTop());
            assertEquals(what, first.getTextSize(), t.getTextSize(), 0.01f);
            // Drawn whole: neither wider than its cell nor below the row.
            for (int line = 0; line < t.getLineCount(); line++) {
                assertTrue(what, t.getLayout().getLineMax(line) <= t.getWidth() + 0.5f);
            }
            assertTrue(what, ((ViewGroup) t.getParent()).getChildAt(0).getTop() >= 0);
            assertTrue(what, t.getWidth() < ((ViewGroup) t.getParent()).getWidth());
            assertTrue(what, t.getBottom() <= row.getHeight());
        }
    }

    @Test
    public void daysLineUp() {
        for (int width : new int[] {300, 320, 340, 360, 380}) {
            for (int[][] temps : new int[][][] {COLD, COLDEST, MILD}) {
                check(temps, width, 95, true);
                check(temps, width, 85, false);
            }
        }
    }

    @Test
    public void mildWeekStaysOnOneLine() {
        TextView t = layOut(MILD, 358, 95, true).findViewById(TEMP[0]);
        assertEquals(1, t.getLineCount());
        assertEquals("9° 6°", t.getText().toString());
    }

    @Test
    public void highComesFirstInAColdWeek() {
        TextView t = layOut(COLD, 358, 95, true).findViewById(TEMP[1]);
        assertEquals("-5°\n-10°", t.getText().toString());
    }

    /** Draws the row to PREVIEW_DIR when it is set. */
    @Test
    public void render() throws Exception {
        org.junit.Assume.assumeTrue(System.getenv("PREVIEW_DIR") != null);
        for (int[][] temps : new int[][][] {COLD, MILD}) {
            View row = layOut(temps, 358, 95, true);
            Bitmap b =
                    Bitmap.createBitmap(row.getWidth(), row.getHeight(), Bitmap.Config.ARGB_8888);
            b.eraseColor(0xFF35424E);
            row.draw(new Canvas(b));
            try (FileOutputStream out =
                    new FileOutputStream(
                            new File(System.getenv("PREVIEW_DIR"), "day_row_" + (temps == COLD ? "cold" : "mild") + ".png"))) {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
        }
    }
}
