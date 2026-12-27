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

    @Test
    public void stormUndersides() {
        StormLight light = new StormLight();
        assertEquals(300f, light.layerEdge(StormLight.LAYERS - 1, 1000f), 0.1f);
        light.tallClouds = true;
        assertEquals(400f, light.layerEdge(StormLight.LAYERS - 1, 1000f), 0.1f);
    }

    private static void overcast(int w, int h, boolean tall) throws Exception {
        float share = tall ? 0.6f : 0.3f;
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
                    false);
        }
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
