package kr.weathermood.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class GlassDropsTest {
    private static final float WIDTH = 400f;
    private static final float HEIGHT = 870f;

    /** The app's value at 50% rain. */
    private static final float USUAL = 0.393f;

    private static int lying(GlassDrops g) {
        int n = 0;
        for (GlassDrops.Drop d : g.drops) {
            if (d.into == null && d.gone < 0 && g.age(d) >= 0) {
                n++;
            }
        }
        return n;
    }

    /** Share of the pane under water. */
    private static float cover(GlassDrops g) {
        double area = 0;
        for (GlassDrops.Drop d : g.drops) {
            if (d.into == null && d.gone < 0 && g.age(d) >= 0) {
                area += Math.PI * d.r * d.r;
            }
        }
        return (float) (area / (g.width * g.height));
    }

    /** The user's rule: a bead comes only from a landing, and goes only by joining or running off. */
    @Test
    public void nothingAppearsOrVanishesByItself() {
        for (float fps : new float[] {30f, 15f, 10f}) {
            GlassDrops g = new GlassDrops(WIDTH, HEIGHT, 5);
            Set<GlassDrops.Drop> before = new HashSet<>();
            int joined = 0;
            int ranOff = 0;
            for (int i = 0; i < 90 * fps; i++) {
                g.advance(1f / fps, USUAL);
                Set<GlassDrops.Drop> now = new HashSet<>(g.drops);
                for (GlassDrops.Drop d : now) {
                    if (!before.contains(d)) {
                        assertTrue("seen from its flight or landing on", g.age(d) <= 1.01f / fps);
                    }
                }
                for (GlassDrops.Drop d : before) {
                    if (!now.contains(d)) {
                        assertTrue("joined or ran off", d.into != null || d.y > HEIGHT);
                        joined += d.into != null ? 1 : 0;
                        ranOff += d.into == null ? 1 : 0;
                    }
                }
                before = now;
            }
            assertTrue("beads join", joined > 100);
            assertTrue("drops run off the bottom", ranOff > 10);
        }
    }

    @Test
    public void startsDryAndFillsByLandings() {
        GlassDrops g = new GlassDrops(WIDTH, HEIGHT, 1);
        assertEquals(0, g.drops.size());
        g.advance(1f / 30f, USUAL);
        assertEquals(0, lying(g));
        g.advance(10f, USUAL);
        assertTrue(lying(g) > 40);
    }

    /** 30% fewer beads than the second mock-up had (307 after 30 s, 548 later), as the user asked. */
    @Test
    public void holdsAsManyBeadsAsChosenAndNeverFillsUp() {
        int early = 0;
        int late = 0;
        for (int seed = 1; seed <= 8; seed++) {
            GlassDrops g = new GlassDrops(WIDTH, HEIGHT, seed);
            g.advance(30f, USUAL);
            early += lying(g);
            for (int minute = 1; minute <= 10; minute++) {
                g.advance(60f, USUAL);
                late += minute > 3 ? lying(g) : 0;
                assertTrue("never fills up", cover(g) < 0.12f);
            }
        }
        System.out.println("beads after 30 s " + early / 8 + ", 4-10 min " + late / 56);
        assertEquals(206, early / 8f, 25f);
        assertEquals(394, late / 56f, 45f);
    }

    @Test
    public void heaviestRainOnAWideScreenStaysBounded() {
        GlassDrops g = new GlassDrops(900f, 800f, 3);
        for (int minute = 0; minute < 10; minute++) {
            g.advance(60f, 1f);
            assertTrue("cover " + cover(g), cover(g) < 0.12f);
            assertTrue("beads " + g.drops.size(), g.drops.size() < 1500);
        }
    }

    @Test
    public void aRunningDropKeepsGoingDown() {
        GlassDrops g = new GlassDrops(WIDTH, HEIGHT, 2);
        java.util.Map<GlassDrops.Drop, Float> last = new java.util.HashMap<>();
        int seen = 0;
        for (int i = 0; i < 1800; i++) {
            g.advance(1f / 30f, USUAL);
            for (GlassDrops.Drop d : g.drops) {
                if (d.runs && d.into == null && d.gone < 0) {
                    Float y = last.put(d, d.y);
                    if (y != null) {
                        assertTrue("never stops", d.y > y);
                        assertTrue("no jump", d.y - y < 25f);
                        seen++;
                    }
                }
            }
        }
        assertTrue(seen > 300);
    }

    @Test
    public void aBeadLyingStillDoesNotChange() {
        GlassDrops g = new GlassDrops(WIDTH, HEIGHT, 4);
        g.advance(40f, USUAL);
        java.util.Map<GlassDrops.Drop, float[]> last = new java.util.HashMap<>();
        int still = 0;
        for (int i = 0; i < 600; i++) {
            g.advance(1f / 30f, USUAL);
            for (GlassDrops.Drop d : g.drops) {
                if (!g.still(d)) {
                    last.remove(d);
                    continue;
                }
                float[] now = {d.x, d.y, g.drawnRadius(d)};
                float[] was = last.put(d, now);
                if (was != null) {
                    assertEquals(was[0], now[0], 0f);
                    assertEquals(was[1], now[1], 0f);
                    assertEquals(was[2], now[2], 0f);
                    assertEquals(0f, g.flatness(d), 0f);
                    assertEquals(0f, g.tremble(d), 0.001f);
                    still++;
                }
            }
        }
        // Most beads lie still, so most of the drawing can be kept.
        assertTrue("share " + still / 600f / lying(g), still / 600f > 0.7f * lying(g));
    }

    /** Beads stay through a pause; a new rain or a new screen size starts on a dry pane. */
    @Test
    public void thePaneStartsDryOnlyForANewRain() {
        RainGlassRenderer r = new RainGlassRenderer();
        float t = 5f;
        r.advancePane(WIDTH, HEIGHT, t, USUAL);
        for (int i = 0; i < 300; i++) {
            t += 1f / 30f;
            r.advancePane(WIDTH, HEIGHT, t, USUAL);
        }
        GlassDrops pane = r.pane();
        assertFalse(pane.drops.isEmpty());
        r.pause();
        r.advancePane(WIDTH, HEIGHT, t, USUAL);
        assertSame(pane, r.pane());
        r.advancePane(WIDTH, HEIGHT, t + 20f, USUAL);
        assertNotSame(pane, r.pane());
        assertTrue(r.pane().drops.isEmpty());
        pane = r.pane();
        r.advancePane(800f, HEIGHT, t + 20f, USUAL);
        assertNotSame(pane, r.pane());
    }
}
