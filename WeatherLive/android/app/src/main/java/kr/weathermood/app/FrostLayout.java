package kr.weathermood.app;

import java.util.Random;

/**
 * Where the frost crystals sit on the glass. Real frost starts at the edges
 * and corners of a window and creeps inward, so crystals are packed near the
 * edges (largest and earliest there) and thin out, smaller and later, toward
 * the middle, which stays clear.
 */
final class FrostLayout {
    static final int MAX = 112;
    int count;
    final float[] x = new float[MAX];
    final float[] y = new float[MAX];
    final float[] width = new float[MAX];

    /** Growth time before this crystal starts (0..5.1 scale of FrostTexture). */
    final float[] depth = new float[MAX];

    final float[] angle = new float[MAX];

    /** type (bits 0-1) | growth duration / 0.0129 (bits 2-10) | alpha (bits 11+). */
    final int[] tile = new int[MAX];

    final boolean[] edge = new boolean[MAX];

    void generate(long epoch, float w, float height) {
        Random r = new Random(epoch * 31L + 7L);
        float scale = Math.min(1.0f, height / 620.0f);
        // 56 crystals around a phone screen; more along the longer edges of a wide one.
        count = Math.min(MAX, Math.round(56f * (w + height) / (400f + height)));
        float perimeter = 2f * (w + height);
        for (int i = 0; i < count; i++) {
            // Distance in from the nearest edge: mostly close to it.
            float d = 4f + (float) Math.pow(r.nextFloat(), 1.9) * 120f;
            float along;
            if (r.nextFloat() < 0.35f) {
                // Corners collect the most frost.
                along = (r.nextInt(4) * 0.25f + (r.nextFloat() - 0.5f) * 0.08f) * perimeter;
            } else {
                along = r.nextFloat() * perimeter;
            }
            along = ((along % perimeter) + perimeter) % perimeter;
            float px;
            float py;
            if (along < w) {
                px = along;
                py = d;
            } else if (along < w + height) {
                px = w - d;
                py = along - w;
            } else if (along < 2f * w + height) {
                px = 2f * w + height - along;
                py = height - d;
            } else {
                px = d;
                py = perimeter - along;
            }
            x[i] = px;
            y[i] = py;
            float inward = d / 124f;
            width[i] =
                    (22f + (1f - inward) * 46f * (0.55f + 0.45f * r.nextFloat()))
                            * (0.8f + 0.2f * scale);
            angle[i] = r.nextFloat() * 90f - 45f;
            depth[i] = inward * 2.3f + r.nextFloat() * 0.5f;
            int type = r.nextInt(3);
            int duration = Math.round((1.5f + r.nextFloat() * 1.1f) / 0.0129f);
            int alpha = 170 + r.nextInt(70);
            tile[i] = (alpha << 11) | (duration << 2) | type;
            edge[i] = d < 30f;
        }
    }

    FrostLayout() {}
}
