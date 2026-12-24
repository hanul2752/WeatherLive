package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class SnowFallTest {
    private static final float WIDTH = 400.0f;
    private static final float HEIGHT = 870.0f;
    private static final float STEP = 1.0f / 30.0f;
    private static final int COUNT = 100;

    private static float[][] seeds() {
        Random random = new Random(7);
        float[][] seeds = new float[256][32];
        for (float[] row : seeds) {
            for (int k = 0; k < row.length; k++) {
                row[k] = random.nextFloat();
            }
        }
        return seeds;
    }

    /** Two minutes: no jumps in mid-air, never upward for long, reaches the bottom, stays evenly spread. */
    @Test
    public void fallsSmoothlyToTheBottomAndStaysSpread() {
        float[][] seeds = seeds();
        SnowFall snow = new SnowFall();
        ParticleMotion.Sample s = new ParticleMotion.Sample();
        float[] lastX = new float[COUNT];
        float[] lastY = new float[COUNT];
        float[] lastBorn = new float[COUNT];
        int[] columns = new int[4];
        int[] rows = new int[4];
        int seen = 0;
        int reachedBottom = 0;
        float moved = 0.0f;
        float drifted = 0.0f;
        for (int frame = 0; frame < 3600; frame++) {
            float t = frame * STEP;
            snow.advance(t, COUNT, WIDTH, HEIGHT, seeds);
            for (int i = 0; i < COUNT; i++) {
                snow.place(i, seeds[i], s);
                assertTrue(
                        "in view",
                        s.x >= -28.0f
                                && s.x <= WIDTH + 28.0f
                                && s.y >= -28.0f
                                && s.y <= HEIGHT + 28.0f);
                if (frame > 0 && s.born == lastBorn[i]) {
                    float dx = s.x - lastX[i];
                    float dy = s.y - lastY[i];
                    assertTrue("always sinking", dy > 0.0f);
                    assertTrue("no jump", Math.hypot(dx, dy) < 6.0f);
                    moved += dy;
                    drifted += dx;
                    seen++;
                } else if (frame > 0 && s.y < 0.0f && lastY[i] > HEIGHT) {
                    reachedBottom++;
                }
                if (s.x >= 0.0f && s.x < WIDTH && s.y >= 0.0f && s.y < HEIGHT) {
                    columns[(int) (s.x / WIDTH * 4)]++;
                    rows[(int) (s.y / HEIGHT * 4)]++;
                }
                lastX[i] = s.x;
                lastY[i] = s.y;
                lastBorn[i] = s.born;
            }
        }
        assertTrue("flakes reach the bottom", reachedBottom > COUNT);
        assertEven(columns);
        assertEven(rows);
        float speed = moved / seen / STEP / HEIGHT;
        float slant = (float) Math.toDegrees(Math.atan2(drifted, moved));
        System.out.printf(
                "snow: %.3f screen heights/s, %.1f degrees off straight down%n", speed, slant);
        assertTrue("gentle: " + speed, speed > 0.05f && speed < 0.13f);
        assertTrue("slanted a little: " + slant, slant > 5.0f && slant < 25.0f);
    }

    /** At depth 1 a flake falls faster on the screen than at depth 0. */
    @Test
    public void nearFlakesFallFaster() {
        assertTrue(fallen(1.0f) > 1.8f * fallen(0.0f));
    }

    /** The same time drawn twice does not move anything. */
    @Test
    public void standsStillWhenTimeStands() {
        float[][] seeds = seeds();
        SnowFall snow = new SnowFall();
        ParticleMotion.Sample s = new ParticleMotion.Sample();
        snow.advance(1.0f, COUNT, WIDTH, HEIGHT, seeds);
        snow.advance(1.03f, COUNT, WIDTH, HEIGHT, seeds);
        snow.place(3, seeds[3], s);
        float y = s.y;
        snow.advance(1.03f, COUNT, WIDTH, HEIGHT, seeds);
        snow.place(3, seeds[3], s);
        assertEquals(y, s.y, 0.0f);
    }

    private static float fallen(float depth) {
        float[][] seeds = seeds();
        seeds[0][7] = depth;
        SnowFall snow = new SnowFall();
        ParticleMotion.Sample s = new ParticleMotion.Sample();
        snow.advance(0.0f, 1, WIDTH, HEIGHT, seeds);
        snow.place(0, seeds[0], s);
        float from = s.y;
        for (int frame = 1; frame <= 60; frame++) {
            snow.advance(frame * STEP, 1, WIDTH, HEIGHT, seeds);
        }
        snow.place(0, seeds[0], s);
        return s.y - from;
    }

    private static void assertEven(int[] parts) {
        int sum = 0;
        for (int part : parts) {
            sum += part;
        }
        for (int part : parts) {
            assertEquals("evenly spread", 0.25f, part / (float) sum, 0.06f);
        }
    }
}
