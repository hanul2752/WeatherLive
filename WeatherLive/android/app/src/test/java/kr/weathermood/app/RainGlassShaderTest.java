package kr.weathermood.app;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.HardwareRenderer;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.media.Image;
import android.media.ImageReader;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The shaders compile and take every value the app gives them, for each stage of a drop. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RainGlassShaderTest {
    @Test
    public void drawsEveryStageOfADrop() {
        // Robolectric's Skia is older than any phone with RuntimeShader: it knows sample(), not
        // eval().
        String common =
                RainGlassShader.COMMON.replace(
                        "blurTex.eval(p*blurScale)", "sample(blurTex,p*blurScale)");
        RainGlassShader shader = new RainGlassShader(common);
        Bitmap photo = Bitmap.createBitmap(360, 783, Bitmap.Config.ARGB_8888);
        photo.eraseColor(Color.rgb(90, 110, 130));
        GlassDrops pane = new GlassDrops(400f, 870f, 7);
        boolean flat = false;
        boolean joining = false;
        boolean running = false;
        boolean still = false;
        for (int i = 0; i < 900; i++) {
            pane.advance(1f / 30f, 0.39f);
            if (i % 200 == 0) {
                shader.setBackground(i % 400 == 0 ? null : photo);
            }
            RenderNode node = new RenderNode("test");
            node.setPosition(0, 0, 400, 870);
            RecordingCanvas canvas = node.beginRecording();
            assertTrue(canvas.isHardwareAccelerated());
            shader.draw(canvas, pane, 0.8f);
            node.endRecording();
            for (GlassDrops.Drop d : pane.drops) {
                flat |= pane.flatness(d) > 0.5f;
                joining |= d.partner != null;
                running |= d.runs;
                still |= d.picture != null;
            }
        }
        assertTrue(flat && joining && running && still);

        // On the screen: a bead shows where it lies, also when its kept drawing is used.
        int scale = 2;
        RenderNode node = new RenderNode("screen");
        node.setPosition(0, 0, 400 * scale, 870 * scale);
        RecordingCanvas canvas = node.beginRecording();
        canvas.drawColor(Color.rgb(90, 110, 130));
        canvas.scale(scale, scale);
        shader.setBackground(photo);
        shader.draw(canvas, pane, 1f);
        node.endRecording();
        Bitmap screen = render(node, 400 * scale, 870 * scale);
        int beads = 0;
        for (GlassDrops.Drop d : pane.drops) {
            if (pane.still(d) && d.r > 5f && d.x > 10 && d.x < 390 && d.y > 10 && d.y < 860) {
                int top =
                        screen.getPixel(
                                Math.round(d.x * scale), Math.round((d.y - d.r * 0.7f) * scale));
                assertTrue("dark top of the bead", Color.green(top) < 100);
                int middle = screen.getPixel(Math.round(d.x * scale), Math.round(d.y * scale));
                int g = Color.green(middle);
                assertTrue("no black band across the middle, " + g, g > 40);
                beads++;
            }
        }
        assertTrue(beads > 5);
        shader.release();
    }

    private static Bitmap render(RenderNode node, int width, int height) {
        ImageReader reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 1);
        HardwareRenderer renderer = new HardwareRenderer();
        renderer.setSurface(reader.getSurface());
        renderer.setContentRoot(node);
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw();
        try (Image image = reader.acquireNextImage()) {
            Image.Plane plane = image.getPlanes()[0];
            Bitmap b =
                    Bitmap.createBitmap(plane.getRowStride() / 4, height, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(plane.getBuffer());
            return b;
        } finally {
            renderer.destroy();
            reader.close();
        }
    }
}
