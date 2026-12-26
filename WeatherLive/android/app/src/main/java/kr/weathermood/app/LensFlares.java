package kr.weathermood.app;

import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/**
 * Extra lens-flare shapes for the sunny effect, on top of the existing round
 * and hexagonal ghosts: a long blue anamorphic streak through the sun, a faint
 * rainbow ring, octagonal and pentagonal aperture ghosts in soft tints, a
 * chain of small chromatic dots, rainbow crescents, hexagons whose red, green
 * and blue edges come apart, and wide soft glows. All of them lie on the line
 * from the sun through the middle of the screen, as real flares do, and breathe
 * slightly. Drawn with the normal blend on purpose: the sunny effect goes through
 * a layer of its own while petals and leaves are drawn straight on the photo, and
 * a screen blend washed the colours out in the second case only.
 */
final class LensFlares {
    // Tuning: STRENGTH is the brightness of every shape here (1 = the plain values below).
    private static final float STRENGTH = 1.45f;

    /** Wide soft glows: place on the line (0 = sun, 1 = screen middle), radius, alpha. */
    private static final float[][] GLOWS = {{0.72f, 62f, 0.55f}, {1.68f, 96f, 0.6f}};

    /** Colour-split hexagons: place, radius, alpha. */
    private static final float[][] PRISMS = {
        {0.46f, 9f, 0.75f}, {1.12f, 21f, 0.6f}, {1.4f, 13f, 0.8f}, {1.96f, 40f, 0.5f}
    };

    /** Rainbow crescents: place, radius, alpha, and which way they open (1 = away from the sun). */
    private static final float[][] CRESCENTS = {{0.8f, 66f, 0.75f, -1f}, {1.5f, 98f, 0.8f, 1f}};

    private static final int[] PRISM_COLORS = {0xFFFF5040, 0xFF40FF70, 0xFF4870FF};

    /** How far the red, green and blue hexagons differ in size. */
    private static final float PRISM_SPLIT = 0.07f;

    private final Path octagon = polygon(8, 22.5f);
    private final Path pentagon = polygon(5, -90f);
    private final Path hexagon = polygon(6, 0f);
    private final Shader streak =
            new LinearGradient(
                    -1f,
                    0f,
                    1f,
                    0f,
                    new int[] {0x00A8C8FF, 0x5A9CC4FF, 0xC8DDEBFF, 0x5A9CC4FF, 0x00A8C8FF},
                    new float[] {0f, 0.3f, 0.5f, 0.7f, 1f},
                    Shader.TileMode.CLAMP);
    private final Shader rainbow =
            new RadialGradient(
                    0f,
                    0f,
                    1f,
                    new int[] {
                        0x00FFFFFF,
                        0x00FFFFFF,
                        0x30FF4060,
                        0x34FFB040,
                        0x30F8F060,
                        0x3060E080,
                        0x304090FF,
                        0x307050E0,
                        0x007050E0
                    },
                    new float[] {0f, 0.8f, 0.84f, 0.87f, 0.9f, 0.925f, 0.95f, 0.975f, 1f},
                    Shader.TileMode.CLAMP);
    private final Shader[] tints = {
        ghost(0x58FFD27A),
        ghost(0x5086E8C8),
        ghost(0x50B48CFF),
        ghost(0x54FF9AB4),
        ghost(0x5078C8FF)
    };
    private final Shader dot =
            new RadialGradient(
                    0f,
                    0f,
                    1f,
                    new int[] {0xB0FFFFFF, 0x50FFFFFF, 0x00FFFFFF},
                    new float[] {0f, 0.4f, 1f},
                    Shader.TileMode.CLAMP);
    private final Shader[] glows = {glow(0x50FFB070), glow(0x4860C8D8)};
    private final Shader[] prisms = {
        prism(PRISM_COLORS[0]), prism(PRISM_COLORS[1]), prism(PRISM_COLORS[2])
    };

    /** A rainbow band that fades out towards -x, leaving a crescent on the +x side. */
    private final Shader crescent =
            new ComposeShader(
                    new RadialGradient(
                            0f,
                            0f,
                            1f,
                            new int[] {
                                0x005060FF,
                                0x005060FF,
                                0x505060FF,
                                0x7040D0E0,
                                0x80A0F080,
                                0x90FFD050,
                                0x80FF6040,
                                0x00FF4040
                            },
                            new float[] {0f, 0.7f, 0.8f, 0.86f, 0.9f, 0.94f, 0.97f, 1f},
                            Shader.TileMode.CLAMP),
                    new LinearGradient(
                            0.1f,
                            0f,
                            1f,
                            0f,
                            new int[] {0x00FFFFFF, 0x60FFFFFF, 0xFFFFFFFF},
                            new float[] {0f, 0.5f, 1f},
                            Shader.TileMode.CLAMP),
                    PorterDuff.Mode.DST_IN);
    private static final android.graphics.ColorFilter[] DOT_TINTS = {
        tint(0xFFFFE6A0), tint(0xFFB4F0FF), tint(0xFFFFC4E0), tint(0xFFC8FFC0), tint(0xFFD6C8FF)
    };

    private static android.graphics.ColorFilter tint(int color) {
        return new android.graphics.PorterDuffColorFilter(
                color, android.graphics.PorterDuff.Mode.MULTIPLY);
    }

    private static Shader ghost(int color) {
        int clear = color & 0x00FFFFFF;
        int edge = (Math.min(255, ((color >>> 24) & 255) * 3 / 2) << 24) | clear;
        return new RadialGradient(
                0f,
                0f,
                1f,
                new int[] {color, color, edge, clear},
                new float[] {0f, 0.7f, 0.92f, 1f},
                Shader.TileMode.CLAMP);
    }

    private static Shader glow(int color) {
        int clear = color & 0x00FFFFFF;
        int half = ((color >>> 24) / 2 << 24) | clear;
        return new RadialGradient(
                0f,
                0f,
                1f,
                new int[] {color, half, clear},
                new float[] {0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);
    }

    /** Dim in the middle, brighter towards the rim. */
    private static Shader prism(int color) {
        int clear = color & 0x00FFFFFF;
        return new RadialGradient(
                0f,
                0f,
                1f,
                new int[] {clear | 0x30000000, clear | 0x40000000, clear | 0x80000000},
                new float[] {0f, 0.6f, 1f},
                Shader.TileMode.CLAMP);
    }

    private static Path polygon(int sides, float startDeg) {
        Path p = new Path();
        for (int i = 0; i < sides; i++) {
            double a = Math.toRadians(startDeg + i * 360.0 / sides);
            float x = (float) Math.cos(a);
            float y = (float) Math.sin(a);
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.close();
        return p;
    }

    /**
     * @param sx sun position (scene units)
     * @param cx point the flare line passes through (screen middle)
     * @param f overall strength (0..1)
     */
    void draw(
            Canvas canvas, Paint paint, float sx, float sy, float cx, float cy, float t, float f) {
        if (f <= 0.002f) {
            return;
        }
        f *= STRENGTH;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        // Anamorphic streak through the sun.
        canvas.save();
        canvas.translate(sx, sy);
        canvas.scale(300f + 20f * (float) Math.sin(t * 0.7f), 2.6f);
        paint.setShader(streak);
        paint.setAlpha(alpha(0.75f * f));
        canvas.drawRect(-1f, -1f, 1f, 1f, paint);
        canvas.restore();
        float dx = cx - sx;
        float dy = cy - sy;
        // Rainbow ring, centred a little past the middle of the screen.
        canvas.save();
        canvas.translate(sx + dx * 1.25f, sy + dy * 1.25f);
        float ring = 120f + 8f * (float) Math.sin(t * 0.5f);
        canvas.scale(ring, ring);
        paint.setShader(rainbow);
        paint.setAlpha(alpha(0.85f * f));
        canvas.drawCircle(0f, 0f, 1f, paint);
        canvas.restore();
        // Aperture ghosts of different shapes, sizes and tints along the line.
        float[] at = {0.34f, 0.58f, 0.86f, 1.55f, 1.8f};
        float[] size = {15f, 26f, 11f, 34f, 19f};
        for (int i = 0; i < at.length; i++) {
            float k = at[i] + 0.015f * (float) Math.sin(t * 0.6f + i);
            canvas.save();
            canvas.translate(sx + dx * k, sy + dy * k);
            canvas.rotate(12f * (float) Math.sin(t * 0.3f) + i * 9f);
            float s = size[i] * (1f + 0.08f * (float) Math.sin(t * 0.9f + i * 1.7f));
            canvas.scale(s, s);
            paint.setShader(tints[i % tints.length]);
            paint.setAlpha(alpha(f * (0.75f + 0.25f * (float) Math.sin(t * 1.1f + i))));
            canvas.drawPath(i % 2 == 0 ? octagon : pentagon, paint);
            canvas.restore();
        }
        // A short chain of small chromatic dots.
        for (int i = 0; i < 6; i++) {
            float k = 0.95f + i * 0.07f;
            canvas.save();
            canvas.translate(sx + dx * k, sy + dy * k);
            float s = 2.4f + (i % 3) * 1.3f;
            canvas.scale(s, s);
            paint.setShader(dot);
            paint.setColorFilter(DOT_TINTS[i % DOT_TINTS.length]);
            paint.setAlpha(alpha(0.9f * f));
            canvas.drawCircle(0f, 0f, 1f, paint);
            paint.setColorFilter(null);
            canvas.restore();
        }
        drawGlows(canvas, paint, sx, sy, dx, dy, t, f);
        drawPrisms(canvas, paint, sx, sy, dx, dy, t, f);
        drawCrescents(canvas, paint, sx, sy, dx, dy, t, f);
        paint.setShader(null);
    }

    private void drawGlows(
            Canvas canvas, Paint paint, float sx, float sy, float dx, float dy, float t, float f) {
        for (int i = 0; i < GLOWS.length; i++) {
            float[] g = GLOWS[i];
            float s = g[1] * (1f + 0.06f * (float) Math.sin(t * 0.55f + i * 2f));
            canvas.save();
            canvas.translate(sx + dx * g[0], sy + dy * g[0]);
            canvas.scale(s, s);
            paint.setShader(glows[i]);
            paint.setAlpha(alpha(g[2] * f));
            canvas.drawCircle(0f, 0f, 1f, paint);
            canvas.restore();
        }
    }

    private void drawPrisms(
            Canvas canvas, Paint paint, float sx, float sy, float dx, float dy, float t, float f) {
        for (int i = 0; i < PRISMS.length; i++) {
            float[] p = PRISMS[i];
            float k = p[0] + 0.012f * (float) Math.sin(t * 0.5f + i * 1.3f);
            canvas.save();
            canvas.translate(sx + dx * k, sy + dy * k);
            canvas.rotate(8f * (float) Math.sin(t * 0.25f) + i * 7f);
            paint.setAlpha(alpha(p[2] * f * (0.8f + 0.2f * (float) Math.sin(t * 0.95f + i * 2f))));
            for (int c = 0; c < prisms.length; c++) {
                float s = p[1] * (1f + PRISM_SPLIT * (1 - c));
                canvas.save();
                canvas.scale(s, s);
                paint.setShader(prisms[c]);
                canvas.drawPath(hexagon, paint);
                canvas.restore();
            }
            canvas.restore();
        }
    }

    private void drawCrescents(
            Canvas canvas, Paint paint, float sx, float sy, float dx, float dy, float t, float f) {
        float axis = (float) Math.toDegrees(Math.atan2(dy, dx));
        for (int i = 0; i < CRESCENTS.length; i++) {
            float[] c = CRESCENTS[i];
            float s = c[1] * (1f + 0.04f * (float) Math.sin(t * 0.45f + i * 1.9f));
            canvas.save();
            canvas.translate(sx + dx * c[0], sy + dy * c[0]);
            canvas.rotate(c[3] > 0f ? axis : axis + 180f);
            canvas.scale(s, s);
            paint.setShader(crescent);
            paint.setAlpha(alpha(c[2] * f));
            canvas.drawCircle(0f, 0f, 1f, paint);
            canvas.restore();
        }
    }

    private static int alpha(float a) {
        return Math.max(0, Math.min(255, Math.round(a * 255f)));
    }
}
