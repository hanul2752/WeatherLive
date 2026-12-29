package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

/** What the user was looking at stays put when the data refreshes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h700dp-xhdpi")
public class ScreenStateTest {
    private Application app;

    @Before
    public void seed() throws Exception {
        app = RuntimeEnvironment.getApplication();
        long now = System.currentTimeMillis();
        String place =
                new JSONArray()
                        .put(
                                new JSONObject()
                                        .put("id", "p1")
                                        .put("name", "해운대구")
                                        .put("admin", "부산광역시")
                                        .put("lat", 35.16)
                                        .put("lon", 129.16))
                        .toString();
        Settings.get(app)
                .edit()
                .clear()
                .putBoolean("installDefaults", true)
                .putBoolean("tourShown", true)
                .putString("apiKey", "test")
                .putFloat("lat", 37.56f)
                .putFloat("lon", 126.91f)
                .putString("placeAdmin", "서울특별시")
                .putString("places", place)
                .putLong("updateCheckedAt", now)
                .commit();
        write(
                "national.json",
                new JSONObject().put("fetchedAt", now).put("cities", new JSONArray()));
        write("extras.json", new JSONObject().put("fetchedAt", now));
        write("typhoon.json", new JSONObject().put("fetchedAt", now).put("list", new JSONArray()));
        String issue =
                Instant.now()
                        .atZone(KmaLogic.KST)
                        .format(DateTimeFormatter.ofPattern("yyyyMMddHH"));
        write(
                "air-p1.json",
                new JSONObject()
                        .put("fetchedAt", now)
                        .put("lat", 35.16)
                        .put("lon", 129.16)
                        .put("uv", new JSONObject().put("h0", "4"))
                        .put("uvIssue", issue));
    }

    private void write(String name, JSONObject json) throws Exception {
        Files.write(
                new File(app.getFilesDir(), name).toPath(),
                json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void show(ForecastActivity a, int tab) throws Exception {
        Field f = ForecastActivity.class.getDeclaredField("tab");
        f.setAccessible(true);
        f.setInt(a, tab);
        rebuild(a);
    }

    private static void rebuild(ForecastActivity a) throws Exception {
        java.lang.reflect.Method m = ForecastActivity.class.getDeclaredMethod("render");
        m.setAccessible(true);
        m.invoke(a);
        ShadowLooper.idleMainLooper();
    }

    private static ScrollView scroll(ForecastActivity a) throws Exception {
        return (ScrollView) ((ViewGroup) field(a, "page")).getChildAt(0);
    }

    private static boolean hasText(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(text)) {
            return true;
        }
        for (int i = 0; v instanceof ViewGroup && i < ((ViewGroup) v).getChildCount(); i++) {
            if (hasText(((ViewGroup) v).getChildAt(i), text)) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void scrollStaysAcrossRefreshAndResetsOnAnotherTab() throws Exception {
        ForecastActivity a = Robolectric.buildActivity(ForecastActivity.class).setup().get();
        show(a, 2);
        ScrollView before = scroll(a);
        before.scrollTo(0, 150);
        int y = before.getScrollY();
        assertTrue("page must be scrollable", y > 0);
        rebuild(a);
        assertNotSame(before, scroll(a));
        assertEquals(y, scroll(a).getScrollY());
        rebuild(a);
        assertEquals(y, scroll(a).getScrollY());
        show(a, 3);
        assertEquals(0, scroll(a).getScrollY());
    }

    @Test
    public void uvNamesTheShownPlace() throws Exception {
        ForecastActivity a = Robolectric.buildActivity(ForecastActivity.class).setup().get();
        Places.select(a, 1);
        show(a, 3);
        assertTrue(hasText(scroll(a), "부산광역시 · 기상청"));
    }

    @Test
    public void wallpaperPhotoIsReadOnlyWhenReplaced() throws Exception {
        writePhoto();
        MoodWallpaperService service =
                Robolectric.buildService(MoodWallpaperService.class, new Intent()).create().get();
        MoodWallpaperService.MoodEngine engine = service.new MoodEngine();
        java.lang.reflect.Method load =
                MoodWallpaperService.MoodEngine.class.getDeclaredMethod("loadPhotoIfChanged");
        load.setAccessible(true);
        load.invoke(engine);
        Object first = field(engine, "photo");
        load.invoke(engine);
        assertSame(first, field(engine, "photo"));
        Settings.get(app).edit().putLong("wallpaperPhotoRevision", 5L).commit();
        load.invoke(engine);
        assertNotSame(first, field(engine, "photo"));
    }

    private void writePhoto() throws Exception {
        try (FileOutputStream out = new FileOutputStream(MoodWallpaperService.photoFile(app))) {
            Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.JPEG, 90, out);
        }
    }
}
