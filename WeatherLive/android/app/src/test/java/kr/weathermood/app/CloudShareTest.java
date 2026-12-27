package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** 배경화면 구름은 위 30%에만, 앱 안 날씨 화면 구름은 예전처럼 위 60%까지 보인다(접은·펼친 화면). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CloudShareTest {
    @Test
    public void overcastOnPhone() throws Exception {
        overcast(400, 866, false);
        overcast(400, 866, true);
    }

    @Test
    public void overcastUnfolded() throws Exception {
        overcast(933, 704, false);
        overcast(933, 704, true);
    }

    /** 번개는 구름(흐린 날과 같은 구름) 안에서 시작한다. */
    @Test
    public void lightningLeavesTheClouds() {
        StormLight light = new StormLight();
        assertTrue(light.layerEdge(StormLight.LAYERS - 1, 1000f) < 300f);
        light.tallClouds = true;
        assertTrue(light.layerEdge(StormLight.LAYERS - 1, 1000f) < 600f);
    }

    /** 천둥번개의 구름은 흐린 날 구름과 같은 그림이다. */
    @Test
    public void stormShowsTheOvercastClouds() throws Exception {
        assertTrue(clouds(400, 866, false, false).sameAs(clouds(400, 866, false, true)));
        assertTrue(clouds(400, 866, true, false).sameAs(clouds(400, 866, true, true)));
    }

    /** 번개가 구름을 비출 때 구름 띠 아래에 가로줄이 생기면 안 된다(1.8.22 뒤 시안에서 생겼던 오류). */
    @Test
    public void lightningLeavesNoStraightEdge() throws Exception {
        int w = 400, h = 866;
        android.content.res.AssetManager assets = RuntimeEnvironment.getApplication().getAssets();
        StormLight light = new StormLight();
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int edge = Math.round(h * StormLight.CLOUD_SHARE);
        int strikes = 0;
        for (int i = 0; i < 200; i++) {
            float t = 1f + i * 0.1f;
            b.eraseColor(0xFF405060);
            light.clip(assets, c, new Paint(), h, t, 1f, true);
            light.lightning(c, new Paint(), h, t, 1f);
            Thread.sleep(i < 20 ? 30 : 3);
            if (light.flash() < 0.2f) {
                continue;
            }
            strikes++;
            float step = Math.abs(rowLight(b, edge + 3) - rowLight(b, edge - 3));
            assertTrue("t=" + t + " step " + step, step < 6f);
        }
        assertTrue("some strikes were seen", strikes > 5);
    }

    private static float rowLight(Bitmap b, int y) {
        float sum = 0f;
        for (int x = 0; x < b.getWidth(); x++) {
            int p = b.getPixel(x, y);
            sum += (Color.red(p) + Color.green(p) + Color.blue(p)) / 3f;
        }
        return sum / b.getWidth();
    }

    private static Bitmap clouds(int w, int h, boolean tall, boolean storm) throws Exception {
        StormLight light = new StormLight();
        light.width = w;
        light.tallClouds = tall;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        // The first frame is decoded on another thread: wait for it.
        for (int i = 0; i < 100 && covered(b, h / 10) == 0; i++) {
            Thread.sleep(50);
            b.eraseColor(0);
            light.clip(
                    RuntimeEnvironment.getApplication().getAssets(),
                    c,
                    new Paint(),
                    h,
                    1f,
                    1f,
                    storm);
        }
        return b;
    }

    private static void overcast(int w, int h, boolean tall) throws Exception {
        float share = tall ? 0.6f : 0.3f;
        Bitmap b = clouds(w, h, tall, false);
        assertEquals("clouds fill the top", w, covered(b, h / 10));
        int seen = Math.round(h * share * 2f / 3f);
        assertTrue("still seen at two thirds", covered(b, seen) > w / 2);
        for (int y = Math.round(h * share) + 3; y < h; y++) {
            assertEquals("nothing below, row " + y, 0, covered(b, y));
        }
    }

    private static int covered(Bitmap b, int y) {
        int n = 0;
        for (int x = 0; x < b.getWidth(); x++) {
            if (Color.alpha(b.getPixel(x, y)) > 20) {
                n++;
            }
        }
        return n;
    }
}
