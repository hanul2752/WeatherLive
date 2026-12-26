package kr.weathermood.app;

import static org.junit.Assume.assumeTrue;

import org.junit.Test;

import java.io.PrintWriter;
import java.util.Random;

/** Writes the flight of a few leaves to a CSV (FLIGHT_CSV), to see how they move. */
public class LeafFlightTraceTest {
    @Test
    public void trace() throws Exception {
        String path = System.getenv("FLIGHT_CSV");
        assumeTrue(path != null);
        float[][] seeds = new float[256][32];
        Random r = new Random(7);
        for (float[] s : seeds) for (int k = 0; k < 32; k++) s[k] = r.nextFloat();
        boolean leaves = !"petals".equals(System.getenv("FLIGHT_KIND"));
        LeafFlight f = new LeafFlight();
        ParticleMotion.Sample s = new ParticleMotion.Sample();
        try (PrintWriter out = new PrintWriter(path)) {
            out.println("t,i,x,y,angle,scaleY,gen");
            for (int k = 0; k <= 7200; k++) {
                float t = k / 30.0f;
                f.advance(t, 12, 400.0f, 867.0f, leaves, 1.0f, seeds);
                for (int i = 0; i < 12; i++) {
                    f.place(i, s);
                    out.println(
                            t
                                    + ","
                                    + i
                                    + ","
                                    + s.x
                                    + ","
                                    + s.y
                                    + ","
                                    + s.angle
                                    + ","
                                    + s.scaleY
                                    + ","
                                    + s.generation);
                }
            }
        }
    }
}
