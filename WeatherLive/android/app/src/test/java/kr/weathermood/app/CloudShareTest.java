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

/** 구름은 화면 위 30%에만 보인다(접은 화면·펼친 화면 모두). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CloudShareTest {
    @Test
    public void overcastOnPhone() throws Exception {
        overcast(400, 866);
    }

    @Test
    public void overcastUnfolded() throws Exception {
        overcast(933, 704);
    }

    @Test
    public void stormUndersides() {
        for (int layer = 0; layer < StormLight.LAYERS; layer++) {
            assertTrue(StormLight.layerEdge(layer, 1000f) <= 1000f * StormLight.CLOUD_SHARE + 0.01f);
        }
    }

    private static void overcast(int w, int h) throws Exception {
        assertEquals(0.3f, StormLight.CLOUD_SHARE, 0f);
        StormLight light = new StormLight();
        light.width = w;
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
        assertTrue("still seen at 20%", covered(b, h / 5) > w / 2);
        for (int y = Math.round(h * StormLight.CLOUD_SHARE) + 3; y < h; y++) {
            assertEquals("nothing below 30%, row " + y, 0, covered(b, y));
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
