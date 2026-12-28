package kr.weathermood.app;

import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Writes what the app's GlassDrops does, one line per drop and an "F" line per frame, for preview.py.
 *
 * <p>Dump height amount seed from seconds fps file
 */
final class Dump {
    public static void main(String[] a) throws Exception {
        float height = Float.parseFloat(a[0]);
        float amount = Float.parseFloat(a[1]);
        GlassDrops g = new GlassDrops(400f, height, Long.parseLong(a[2]));
        float from = Float.parseFloat(a[3]);
        int fps = Integer.parseInt(a[5]);
        while (g.time < from) {
            g.advance(1f / 30f, amount);
        }
        StringBuilder s = new StringBuilder();
        int frames = Math.round(Float.parseFloat(a[4]) * fps);
        for (int f = 0; f < frames; f++) {
            g.advance(1f / fps, amount);
            s.append("F\n");
            for (GlassDrops.Drop d : g.drops) {
                float x = d.x;
                float y = d.y;
                float age = g.age(d);
                if (d.thrown && age < 0) {
                    float k = g.thrownWay(d);
                    x = d.outX + (d.x - d.outX) * k;
                    y = d.outY + (d.y - d.outY) * k;
                    age = 0f;
                }
                s.append(
                        String.format(
                                "%.2f %.2f %.3f %.3f %.3f %.3f %.3f %d %.1f %.1f %.4f %.4f %.4f"
                                        + " %.2f %.3f %d",
                                x,
                                y,
                                g.drawnRadius(d),
                                g.flatness(d),
                                g.tremble(d),
                                d.runs ? Math.min(1f, d.v / 220f) : 0f,
                                age,
                                d.runs ? 1 : 0,
                                d.vTrail,
                                d.px,
                                d.py,
                                d.slope,
                                d.bend,
                                d.r,
                                d.gone < 0 ? 0 : g.time - d.gone,
                                d.into == null ? -1 : g.drops.indexOf(d.into)));
                for (float q : d.seed) {
                    s.append(String.format(" %.4f", q));
                }
                s.append('\n');
            }
        }
        Files.write(Paths.get(a[6]), s.toString().getBytes("UTF-8"));
    }
}
