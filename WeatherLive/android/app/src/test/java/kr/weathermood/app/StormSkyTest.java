package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.FileOutputStream;
import java.util.Random;

/** 천둥번개의 새 구름과 번개. 그림 저장: STORM_DIR=폴더. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StormSkyTest {
    private static final int SKY = 0xFF405060;

    private final AssetManager assets = RuntimeEnvironment.getApplication().getAssets();

    /** 구름은 위 30%(앱 안 화면은 40%)에 있고, 흩어진 끝자락만 조금 더 내려온다. 가로줄이 없다. */
    @Test
    public void cloudsStayAtTheTop() throws Exception {
        look(400, 866, 0.3f, "phone");
        look(933, 704, 0.3f, "unfolded");
        look(400, 866, 0.4f, "app");
        look(933, 704, 0.4f, "app-unfolded");
    }

    private void look(int w, int h, float share, String name) throws Exception {
        Bitmap b = sky(w, h, share, 2f);
        // The same shade without the clouds.
        Bitmap shade = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        shade.eraseColor(SKY);
        new StormSky().clouds(assets, new Canvas(shade), w, h, share, 0f, 1f, 0f);
        int most = 0;
        for (int y = 0; y < h * share; y++) {
            most = Math.max(most, differing(b, y, shade.getPixel(0, y)));
        }
        assertTrue(name + ": clouds are seen, " + most, most > w / 2);
        for (int y = Math.round(h * share * 1.13f) + 2; y < h; y++) {
            assertEquals(name + ": nothing below, row " + y, 0, differing(b, y, shade.getPixel(0, y)));
        }
        for (int y = Math.round(h * share * 0.8f); y < h * share * 1.13f; y++) {
            float step = Math.abs(light(b, y) - light(b, y + 1));
            assertTrue(name + ": no straight edge at row " + y + ", " + step, step < 6f);
        }
    }

    /** 펼친 화면에서 나란히 놓인 구름 사이에 세로줄이 보이지 않는다. */
    @Test
    public void noSeamOnAWideScreen() throws Exception {
        for (float share : new float[] {0.3f, 0.4f}) {
            Bitmap b = sky(933, 704, share, 2f);
            int rows = Math.round(704 * share);
            for (int x = 1; x < 932; x++) {
                float line = column(b, x, rows) * 2f - column(b, x - 1, rows);
                line = (line - column(b, x + 1, rows)) / 2f;
                assertTrue("line at column " + x + ": " + line, Math.abs(line) < 1.5f);
            }
        }
    }

    private static float column(Bitmap b, int x, int rows) {
        float sum = 0f;
        for (int y = 0; y < rows; y++) {
            sum += Color.green(b.getPixel(x, y));
        }
        return sum / rows;
    }

    /** 되풀이되는 자리에서 구름이 튀지 않는다. */
    @Test
    public void loopsWithoutAJump() throws Exception {
        float usual = Math.max(change(238, 239), change(0, 1));
        assertTrue(change(239, 0) + " / " + usual, change(239, 0) < usual * 1.15f);
    }

    private float change(int i, int j) throws Exception {
        Bitmap a = BitmapFactory.decodeStream(assets.open(String.format("storm/%03d.webp", i)));
        Bitmap b = BitmapFactory.decodeStream(assets.open(String.format("storm/%03d.webp", j)));
        float sum = 0f;
        // The lower half says how much each cloud covers.
        for (int y = a.getHeight() / 2 + 8; y < a.getHeight(); y += 7) {
            for (int x = 0; x < a.getWidth(); x += 7) {
                sum += Math.abs(Color.green(a.getPixel(x, y)) - Color.green(b.getPixel(x, y)));
            }
        }
        return sum;
    }

    /** 번개는 한 번만 밝아지고 그 뒤로는 꺼지기만 한다(사용자: 마지막에 반짝이지 않게). */
    @Test
    public void strikesNeverFlashAgain() {
        for (StormSky.Strike s : StormSky.Strike.values()) {
            float before = 0f;
            boolean falling = false;
            for (float age = 0f; age < 2f; age += 0.01f) {
                float g = s.glow(age);
                if (g < before - 1e-5f) {
                    falling = true;
                }
                assertFalse(s + " at " + age, falling && g > before + 1e-5f);
                before = g;
            }
            assertTrue(falling);
            assertEquals(0f, before, 0.02f);
        }
    }

    /** 줄기는 칠 때마다 모양이 다르다. */
    @Test
    public void everyChannelIsDifferent() {
        Bitmap a = channel(1);
        assertTrue(a.sameAs(channel(1)));
        assertFalse(a.sameAs(channel(2)));
    }

    private static Bitmap channel(long seed) {
        Bitmap b = Bitmap.createBitmap(588, 1272, Bitmap.Config.ARGB_8888);
        StormSky.Channel c = new StormSky.Channel();
        c.build(new Random(seed), 300f, 150f, 0f);
        c.draw(new Canvas(b), 0.3f, 1f, 1f);
        return b;
    }

    /** 첫 줄기 번개가 치는 순간: 구름 일부만 밝아지고 줄기가 아래까지 이어진다. */
    @Test
    public void theFirstStrike() throws Exception {
        int w = 400, h = 866;
        StormSky sky = new StormSky();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float best = 0f;
        for (int i = 0; i < 80; i++) {
            float t = i < 20 ? 0f : (i - 20) * 0.033f;
            b.eraseColor(SKY);
            sky.clouds(assets, c, w, h, 0.3f, t, 1f, 1f);
            sky.lightning(assets, c, h, 1f);
            Thread.sleep(40);
            if (sky.flash() > best) {
                best = sky.flash();
                save(b, "strike");
                int bright = 0;
                for (int x = 0; x < w; x++) {
                    bright += Color.green(b.getPixel(x, h * 3 / 4)) > 200 ? 1 : 0;
                }
                assertTrue("channel at three quarters: " + bright, best < 0.7f || bright > 0);
                assertTrue("not the whole screen: " + bright, bright < w / 10);
            }
        }
        assertTrue("flash " + best, best > 0.7f);
    }

    /** 구름 아래 사진(가족 얼굴)은 밝게 남는다: 어둡게 하는 처리가 겹치면 안 된다(1.8.23에서 절반 아래로 어두워짐). */
    @Test
    public void thePhotoBelowTheCloudsStaysBright() {
        for (int w : new int[] {400, 933}) {
            StormLight storm = new StormLight();
            storm.width = w;
            Bitmap b = Bitmap.createBitmap(w, 866, Bitmap.Config.ARGB_8888);
            b.eraseColor(0xFFC8C8C8);
            Canvas c = new Canvas(b);
            android.graphics.Paint p = new android.graphics.Paint();
            storm.overcast(c, p, 866, 5f, 1f, true);
            storm.clip(assets, c, p, 866, 5f, 1f, true);
            float sum = 0f;
            for (int y = 433; y < 866; y++) {
                sum += light(b, y);
            }
            float left = sum / 433f / 200f;
            assertTrue(w + ": " + left, left > 0.88f && left < 0.99f);
        }
    }

    /** 배경화면은 투명한 층에 먼저 그린다: 번개 빛이 하늘을 어둡게 하면 안 된다. */
    @Test
    public void lightNeverDarkensTheLayer() throws Exception {
        for (int w : new int[] {400, 933}) {
            StormSky sky = new StormSky();
            Bitmap b = Bitmap.createBitmap(w, 866, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            float best = 0f;
            for (int i = 0; i < 80; i++) {
                b.eraseColor(0);
                sky.clouds(assets, c, w, 866, 0.3f, i < 20 ? 0f : (i - 20) * 0.033f, 1f, 1f);
                int before = Color.alpha(b.getPixel(2, 285));
                sky.lightning(assets, c, 866, 1f);
                Thread.sleep(40);
                best = Math.max(best, sky.flash());
                assertEquals(w + " at " + i, before, Color.alpha(b.getPixel(2, 285)), 6);
            }
            assertTrue("flash " + best, best > 0.7f);
        }
    }

    private Bitmap sky(int w, int h, float share, float t) throws Exception {
        StormSky sky = new StormSky();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        // Frames are decoded on another thread, one after another.
        for (int i = 0; i < 20 + t * 10; i++) {
            b.eraseColor(SKY);
            sky.clouds(assets, c, w, h, share, Math.max(0f, (i - 19) * 0.1f), 1f, 1f);
            Thread.sleep(40);
        }
        assertFalse(sky.missing());
        save(b, w + "x" + h + "-" + share);
        return b;
    }

    private static void save(Bitmap b, String name) throws Exception {
        String dir = System.getenv("STORM_DIR");
        if (dir != null) {
            try (FileOutputStream o = new FileOutputStream(dir + "/" + name + ".png")) {
                b.compress(Bitmap.CompressFormat.PNG, 100, o);
            }
        }
    }

    private static int differing(Bitmap b, int y, int colour) {
        int n = 0;
        for (int x = 0; x < b.getWidth(); x++) {
            n += Math.abs(Color.green(b.getPixel(x, y)) - Color.green(colour)) > 4 ? 1 : 0;
        }
        return n;
    }

    private static float light(Bitmap b, int y) {
        float sum = 0f;
        for (int x = 0; x < b.getWidth(); x++) {
            sum += Color.green(b.getPixel(x, y));
        }
        return sum / b.getWidth();
    }
}
