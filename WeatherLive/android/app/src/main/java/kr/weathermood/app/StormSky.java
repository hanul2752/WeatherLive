package kr.weathermood.app;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.InputStream;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 천둥번개의 하늘: one continuous body of storm cloud that swells like rising vapour, drifts in from
 * the lower left, draws away to the upper right and leaves gaps, with lightning among it. The clouds
 * are drawn beforehand (tools/storm_sky, no photographs) as a clip that loops without a seam; so is
 * the light every strike throws on them. The channels are drawn here, a new shape every time.
 */
final class StormSky {
    // ① 원칙: measures. Lengths in FILM units: the picture is 588 wide.

    private static final float FILM = 588f;
    private static final int FRAMES = 240;
    private static final float FPS = 10f;
    private static final int FRAME_W = 766;
    private static final int FRAME_H = 560;

    /** Row where the lower half of a picture begins. */
    private static final int MASK = FRAME_H + ClipPlayer.COVER_GAP;

    /** Clip seconds per second of the effect at the usual speed (50 of 100 runs it at 1.11). */
    private static final float PACE = 0.9f;

    /** The picture reaches a little lower than the clouds' share of the screen (rags of vapour). */
    private static final float PICTURE = 430f / 382f;

    /** The picture may be widened this much before a second one stands beside it (unfolded screen). */
    private static final float STRETCH = 1.25f;

    /** Pictures side by side melt into each other over this part of their width. */
    private static final float OVERLAP = 0.2f;

    /** The photo is dimmed under a storm (approved with the film). */
    private static final int DIM = 0x73;

    /** The same further down, where the faces in the photo are: the clouds' shade ends below them. */
    private static final int DIM_BELOW = 0x00;

    /** How far below the clouds the shade ends, as a part of the screen. */
    private static final float DIM_FADE = 0.12f;

    /** Frames of light kept for each strike. */
    private static final int LIT = 10;

    /** Lit frames held ready at a time. */
    private static final int AHEAD = 4;

    /** Start (seconds into the loop), where it leaves the cloud, lean, how long it glows; far: light only. */
    enum Strike {
        A(0.367f, 344f, 152f, -0.08f, 0.80f, false),
        B(3.667f, 124f, 150f, 0f, 0.60f, true),
        C(9.067f, 338f, 142f, -0.12f, 0.85f, false),
        D(12.367f, 164f, 160f, 0f, 0.55f, true),
        E(14.667f, 294f, 168f, 0.16f, 0.80f, false),
        F(18.267f, 404f, 142f, 0f, 0.55f, true),
        G(21.067f, 254f, 140f, -0.05f, 0.85f, false);

        final float start;
        final float x;
        final float y;
        final float lean;
        final float lasts;
        final boolean far;

        Strike(float start, float x, float y, float lean, float lasts, boolean far) {
            this.start = start;
            this.x = x;
            this.y = y;
            this.lean = lean;
            this.lasts = lasts;
            this.far = far;
        }

        /** The leader comes down, the return stroke flares, then it only dies away: no second flash. */
        float glow(float age) {
            if (age < 0f || age > lasts * 2f) {
                return 0f;
            }
            float x = Math.min(1f, age / (far ? 0.07f : 0.16f));
            return x
                    * x
                    * (3f - 2f * x)
                    * (float) Math.exp(-Math.max(0f, age - 0.2f) / (lasts * 0.3f));
        }
    }

    // ② 기본 동작

    private Panel[] panels = {};
    private float flash;
    private volatile boolean missing;

    /** Dims the photo and draws the clouds over the top {@code share} of the screen. */
    void clouds(
            AssetManager assets,
            Canvas canvas,
            float width,
            float height,
            float share,
            float t,
            float f,
            float solid) {
        place(width, height * share);
        dim(canvas, width, height, share, f);
        for (Panel p : panels) {
            p.clouds(assets, canvas, t * PACE, solid);
        }
    }

    private final Paint shade = new Paint();
    private float shadeHeight = -1f;
    private float shadeShare = -1f;

    private void dim(Canvas canvas, float width, float height, float share, float f) {
        if (shadeHeight != height || shadeShare != share) {
            shadeHeight = height;
            shadeShare = share;
            shade.setShader(
                    new LinearGradient(
                            0f,
                            0f,
                            0f,
                            height,
                            new int[] {DIM << 24, DIM << 24, DIM_BELOW << 24, DIM_BELOW << 24},
                            new float[] {0f, share, share + DIM_FADE, 1f},
                            Shader.TileMode.CLAMP));
        }
        shade.setAlpha(Math.round(255f * Math.max(0f, Math.min(1f, f))));
        canvas.drawRect(0f, 0f, width, height, shade);
    }

    /** The light on the clouds and the channels, over {@link #clouds}. */
    void lightning(AssetManager assets, Canvas canvas, float height, float f) {
        flash = 0f;
        for (int i = 0; i < panels.length; i++) {
            flash = Math.max(flash, panels[i].lightning(assets, canvas, height, f, i));
        }
    }

    /** 0..1: how bright the lightning is right now (lights the rain). */
    float flash() {
        return flash;
    }

    /** True if the pictures cannot be read; the caller then shows the overcast clouds instead. */
    boolean missing() {
        return missing;
    }

    /** One picture as wide as a phone; as many as it takes, half melted together, on a wide screen. */
    private void place(float width, float band) {
        float h = band * PICTURE;
        float w = h * FRAME_W / FRAME_H;
        int n = 1;
        if (width > w * STRETCH) {
            n = (int) Math.ceil((width / w - OVERLAP) / (1f - OVERLAP) - 0.02f);
        } else {
            w = Math.max(w, width);
        }
        if (panels.length != n) {
            panels = new Panel[n];
            for (int i = 0; i < n; i++) {
                panels[i] = new Panel(i * FRAMES / n);
            }
        }
        float step = n == 1 ? 0f : (width - w) / (n - 1);
        float left = n == 1 ? (width - w) / 2f : 0f;
        for (int i = 0; i < n; i++) {
            RectF d = panels[i].dest;
            d.set(left + i * step, 0f, left + i * step + w, h);
            panels[i].melt(i == 0 ? 0f : w - step, i == n - 1 ? 0f : w - step);
        }
    }

    private static final ExecutorService LOADER =
            Executors.newSingleThreadExecutor(
                    r -> {
                        Thread t = new Thread(r, "WeatherLive storm");
                        t.setDaemon(true);
                        return t;
                    });

    /** One picture of the sky with its own place in the loop. */
    private final class Panel {
        final RectF dest = new RectF();

        /** A little more than {@link #dest}: its outermost pixels must be faded out whole, too. */
        private final RectF wide = new RectF();

        private final ClipPlayer clip;
        private final Paint edge = new Paint();
        private float from = -1f;
        private float to = -1f;
        private float at = -1f;
        private int lap;
        private final Channel channel = new Channel();
        private volatile Strike lighting;
        private final Bitmap[] lit = new Bitmap[LIT];
        private volatile boolean loading;
        private final Rect src = new Rect();
        private final RectF whole = new RectF();

        Panel(int first) {
            clip =
                    new ClipPlayer(
                            "storm/%03d.webp",
                            FRAMES, 1, FPS, 0, FRAME_W, FRAME_H,
                            (sheet, tile, out) -> out.set(0, 0, FRAME_W, FRAME_H));
            clip.keepSoftEdges();
            clip.dissolve(first);
            clip.coverBelow();
            edge.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        /** Fades the left and right ends out over {@code l} and {@code r}, into the neighbours. */
        void melt(float l, float r) {
            wide.set(dest.left - 2f, dest.top, dest.right + 2f, dest.bottom);
            if (from == dest.left && to == dest.right) {
                return;
            }
            from = dest.left;
            to = dest.right;
            float w = to - from;
            edge.setShader(
                    l == 0f && r == 0f
                            ? null
                            : new LinearGradient(
                                    from,
                                    0f,
                                    to,
                                    0f,
                                    new int[] {
                                        l > 0f ? 0 : 0xFF000000,
                                        0xFF000000,
                                        0xFF000000,
                                        r > 0f ? 0 : 0xFF000000
                                    },
                                    new float[] {0f, l / w, 1f - r / w, 1f},
                                    Shader.TileMode.CLAMP));
        }

        void clouds(AssetManager assets, Canvas canvas, float t, float solid) {
            int save = edge.getShader() == null ? -1 : canvas.saveLayer(wide, null);
            clip.draw(assets, canvas, t, dest, 0.02f, null, solid);
            if (save >= 0) {
                canvas.drawRect(wide, edge);
                canvas.restoreToCount(save);
            }
            missing |= clip.unavailable();
            float now = clip.at();
            if (now < at) {
                lap++;
            }
            at = now;
        }

        float lightning(AssetManager assets, Canvas canvas, float height, float f, int index) {
            float sec = at / FPS;
            Strike now = null;
            for (Strike s : Strike.values()) {
                // Pictures side by side take turns, so a wide screen is not struck more often.
                boolean mine = (lap + s.ordinal() + index) % panels.length == 0;
                if (mine && sec > s.start - 0.8f && sec < s.start + s.lasts * 2f) {
                    now = s;
                }
            }
            if (now == null || at < 0f) {
                drop();
                return 0f;
            }
            if (now != lighting) {
                drop();
                lighting = now;
            }
            float frame = at - (float) Math.floor(now.start * FPS + 0.01f);
            keepReady(assets, now, (int) Math.floor(frame));
            float age = sec - now.start;
            float g = now.glow(age);
            if (g <= 0.004f) {
                return 0f;
            }
            int k = Math.max(0, Math.min(LIT - 1, (int) frame));
            float part = Math.max(0f, Math.min(1f, frame - k));
            light(canvas, k, g * f * (1f - part));
            light(canvas, Math.min(LIT - 1, k + 1), g * f * part);
            if (!now.far) {
                float u = dest.width() / FILM;
                channel.shape(now, lap * 31L + now.ordinal() * 7L + index * 1009L);
                whole.set(-20f, 0f, Math.max(dest.right, canvasWidth()) + 20f, height);
                int save = canvas.saveLayer(whole, SCREEN);
                canvas.save();
                canvas.translate(dest.left, dest.top);
                canvas.scale(u, u);
                channel.draw(canvas, age, g, f);
                canvas.restore();
                hide(canvas, k);
                canvas.restoreToCount(save);
            }
            return 0.8f * g * f;
        }

        private float canvasWidth() {
            return panels[panels.length - 1].dest.right;
        }

        /** The cloud as this strike lights it, added to the cloud by day. */
        private void light(Canvas canvas, int k, float alpha) {
            Bitmap b = lit[k];
            if (b == null || alpha <= 0.004f) {
                return;
            }
            src.set(0, 0, FRAME_W, FRAME_H);
            int save = edge.getShader() == null ? -1 : canvas.saveLayer(wide, SCREEN);
            LIGHT.setAlpha(Math.round(Math.min(1f, alpha) * 255f));
            LIGHT.setXfermode(save >= 0 ? null : SCREEN.getXfermode());
            canvas.drawBitmap(b, src, dest, LIGHT);
            if (save >= 0) {
                canvas.drawRect(wide, edge);
                canvas.restoreToCount(save);
            }
        }

        /** Takes away what the cloud in front of the channel hides. */
        private void hide(Canvas canvas, int k) {
            if (lit[k] != null) {
                src.set(0, MASK, FRAME_W, MASK + FRAME_H);
                canvas.drawBitmap(lit[k], src, dest, IN_FRONT);
            }
        }

        private void drop() {
            lighting = null;
            for (int i = 0; i < LIT; i++) {
                lit[i] = null;
            }
        }

        private void keepReady(AssetManager assets, Strike s, int k) {
            for (int i = 0; i < Math.min(k, LIT - 1); i++) {
                lit[i] = null;
            }
            if (loading) {
                return;
            }
            for (int i = Math.max(0, k); i < Math.min(LIT, Math.max(0, k) + AHEAD); i++) {
                if (lit[i] == null) {
                    int want = i;
                    loading = true;
                    LOADER.execute(() -> load(assets, s, want));
                    return;
                }
            }
        }

        private void load(AssetManager assets, Strike s, int i) {
            String name = String.format(Locale.ROOT, "storm/s%d%d.webp", s.ordinal(), i);
            try (InputStream in = assets.open(name)) {
                Bitmap b = lightOnly(BitmapFactory.decodeStream(in));
                if (lighting == s) {
                    lit[i] = b;
                }
            } catch (Exception e) {
                missing = true;
            } finally {
                loading = false;
            }
        }
    }

    /**
     * Black becomes clear in the upper half: the wallpaper draws effects on a see-through layer first,
     * where black would darken the photo instead of adding nothing.
     */
    private static Bitmap lightOnly(Bitmap picture) {
        Bitmap b = picture.copy(Bitmap.Config.ARGB_8888, true);
        picture.recycle();
        b.setHasAlpha(true);
        int[] px = new int[FRAME_W * FRAME_H];
        b.getPixels(px, 0, FRAME_W, 0, 0, FRAME_W, FRAME_H);
        for (int i = 0; i < px.length; i++) {
            int red = px[i] >> 16 & 255;
            int green = px[i] >> 8 & 255;
            int blue = px[i] & 255;
            int a = Math.max(red, Math.max(green, blue));
            if (a > 0) {
                red = red * 255 / a;
                green = green * 255 / a;
                blue = blue * 255 / a;
            }
            px[i] = a << 24 | red << 16 | green << 8 | blue;
        }
        b.setPixels(px, 0, FRAME_W, 0, 0, FRAME_W, FRAME_H);
        return b;
    }

    /**
     * A channel the way a real one grows: a leader feels its way down in short uneven steps; thin
     * side leaders leave it, fork and die out. Drawn in FILM units, growing during the first 0.15 s.
     */
    static final class Channel {
        private static final int LEVELS = 4;

        /** Width and brightness of the trunk and of side leaders from their root to their tip. */
        private static final float[] WIDTH = {2.7f, 0.95f, 0.65f, 0.4f};

        private static final float[] LIGHT = {1f, 0.86f, 0.72f, 0.5f};

        /** Glow around the trunk: how wide, how strong (red, green and blue fade apart). */
        private static final float[] GLOW_W = {300f, 190f, 110f, 84f, 56f, 32f, 22f, 13f, 6.5f, 4.2f};

        private static final float[] GLOW_A = {
            0.008f, 0.010f, 0.018f, 0.022f, 0.026f, 0.030f, 0.080f, 0.11f, 0.13f, 0.40f
        };

        /** x0, y0, x1, y1, moment the leader gets there, level. */
        private float[] seg = new float[6 * 1024];

        private int n;
        private float end;
        private long id = Long.MIN_VALUE;
        private int drawn = -1;
        private final Path[] paths = new Path[LEVELS];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Channel() {
            for (int i = 0; i < LEVELS; i++) {
                paths[i] = new Path();
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        private void shape(Strike s, long seed) {
            if (seed != id) {
                id = seed;
                build(new Random(seed * 92821L + 17L), s.x, s.y, s.lean);
            }
        }

        void build(Random r, float x, float y, float lean) {
            n = 0;
            drawn = -1;
            float length = 1500f;
            float[] trunk = walk(r, x, y, lean + 0.1f, length, 0.045f, 0.52f, lean);
            end = add(trunk, 0f, 1f, 0);
            for (int i = 0; i < 9; i++) {
                float q = 0.1f + 0.7f * r.nextFloat();
                int k = Math.min(trunk.length / 2 - 2, (int) (q * trunk.length / 2));
                float side = r.nextBoolean() ? 1f : -1f;
                float len = (0.12f + 0.3f * r.nextFloat()) * length * (1.15f - q);
                float pull = lean + side * (0.15f + 0.6f * r.nextFloat());
                float a = lean + side * (0.45f + 0.6f * r.nextFloat());
                float t = seg[k * 6 + 4];
                float[] b = walk(r, trunk[k * 2], trunk[k * 2 + 1], a, len, 0.05f, 0.55f, pull);
                add(b, t, 1.25f, 1);
                for (int j = 1 + r.nextInt(3); j > 0; j--) {
                    int m = (int) ((0.15f + 0.65f * r.nextFloat()) * (b.length / 2 - 1));
                    float turn = (r.nextBoolean() ? 1f : -1f) * (0.35f + 0.45f * r.nextFloat());
                    float[] c =
                            walk(
                                    r,
                                    b[m * 2],
                                    b[m * 2 + 1],
                                    a + turn,
                                    len * (0.12f + 0.28f * r.nextFloat()),
                                    0.06f,
                                    0.6f,
                                    lean + side * 0.5f);
                    add(c, t + m * 5.6f, 1.3f, 3);
                }
            }
        }

        /** Uneven steps: jagged close up, calm from afar; the heading is drawn back to its aim. */
        private static float[] walk(
                Random r,
                float x,
                float y,
                float aim,
                float length,
                float drift,
                float rough,
                float pull) {
            float[] p = new float[2 * (int) (length / 1.2f + 3f)];
            int n = 0;
            p[n++] = x;
            p[n++] = y;
            for (float s = 0f; s < length; ) {
                float l = (float) Math.exp(1.25 + 0.55 * r.nextGaussian());
                l = Math.max(1.2f, Math.min(11f, l));
                aim += (float) (r.nextGaussian() * drift * Math.sqrt(l)) + (pull - aim) * 0.012f * l;
                double a = aim + r.nextGaussian() * rough;
                x += (float) Math.sin(a) * l;
                y += (float) Math.cos(a) * l;
                p[n++] = x;
                p[n++] = y;
                s += l;
            }
            return java.util.Arrays.copyOf(p, n);
        }

        private float add(float[] p, float t, float rate, int level) {
            int steps = p.length / 2 - 1;
            if ((n + steps) * 6 > seg.length) {
                seg = java.util.Arrays.copyOf(seg, Math.max(seg.length * 2, (n + steps) * 6));
            }
            for (int i = 0; i < steps; i++) {
                int o = n++ * 6;
                System.arraycopy(p, i * 2, seg, o, 4);
                seg[o + 4] = t;
                // A side leader thins out toward its tip.
                seg[o + 5] = level == 1 ? 1 + Math.min(2, i * 3 / steps) : level;
                t += (float) Math.hypot(p[i * 2 + 2] - p[i * 2], p[i * 2 + 3] - p[i * 2 + 1]) * rate;
            }
            return t;
        }

        void draw(Canvas canvas, float age, float g, float f) {
            float grown = (float) Math.pow(Math.max(0f, Math.min(1f, (age + 0.05f) / 0.2f)), 0.8);
            trace(grown);
            float power = (age > 0.2f ? (float) Math.pow(g, 0.8) : 0.55f + 0.45f * g) * f;
            float rest = (float) Math.exp(-Math.max(0f, age - 0.18f) / 0.16f);
            for (int i = 0; i < GLOW_W.length; i++) {
                stroke(canvas, 0, 0xFF6F9CFF, GLOW_W[i], GLOW_A[i] * power);
            }
            for (int level = LEVELS - 1; level > 0; level--) {
                float a = LIGHT[level] * power * rest;
                stroke(canvas, level, 0xFF9DB8FF, WIDTH[level] * 4f, 0.13f * a);
                stroke(canvas, level, 0xFFE9EFFF, WIDTH[level], a);
            }
            stroke(canvas, 0, 0xFFF8FAFF, WIDTH[0], Math.min(1f, 1.35f * power));
        }

        /** The parts the leader has reached so far. */
        private void trace(float grown) {
            int key = Math.round(grown * 1000f);
            if (key == drawn) {
                return;
            }
            drawn = key;
            for (Path p : paths) {
                p.rewind();
            }
            float px = Float.NaN;
            float py = Float.NaN;
            int last = -1;
            for (int i = 0; i < n * 6; i += 6) {
                if (seg[i + 4] > grown * end) {
                    continue;
                }
                int level = (int) seg[i + 5];
                if (level != last || seg[i] != px || seg[i + 1] != py) {
                    paths[level].moveTo(seg[i], seg[i + 1]);
                }
                px = seg[i + 2];
                py = seg[i + 3];
                paths[level].lineTo(px, py);
                last = level;
            }
        }

        private void stroke(Canvas canvas, int level, int color, float width, float alpha) {
            paint.setColor(color);
            paint.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255f))));
            paint.setStrokeWidth(width);
            canvas.drawPath(paths[level], paint);
        }
    }

    // ③ 예외: paints with special blending

    private static final Paint SCREEN = new Paint();
    private static final Paint LIGHT = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final Paint IN_FRONT = new Paint(Paint.FILTER_BITMAP_FLAG);

    static {
        SCREEN.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        // Brightness of the lower half of a lit frame -> how much of the channel is taken away.
        IN_FRONT.setColorFilter(
                new ColorMatrixColorFilter(
                        new float[] {
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 1f, 0f, 0f, 0f
                        }));
        IN_FRONT.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }
}
