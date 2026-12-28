package kr.weathermood.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.util.function.LongSupplier;

final class MoodRenderer {
    private final WindMotion.Sample air;
    private final Matrix airMatrix;
    private final Shader airRibbon;
    private final Shader airVortex;
    private final Path airflow;
    private boolean appearanceDirty;
    private int appearanceLevel;
    private final BillowCloudRenderer billowCloud;
    private final Path bolt;
    private int boltEvent;
    private float boltHeight;
    private Bitmap botanicalAtlas;
    private String cachedEffect;
    private float cachedOpacity;
    private long changed;
    private final SharedPreferences.OnSharedPreferenceChangeListener changes;
    private final LightningGeometry channels;
    private final LongSupplier clock;
    private final CloudFormation.Sample cloud;
    private final RectF cloudBounds;
    private final ColorFilter cloudFlashFilter;
    private final Context context;
    private String current;
    private Bitmap dayCloud;
    private boolean dayCloudLoaded;
    private boolean dirty;
    private final Shader flashBloom;
    private final Path forks;
    private final Shader frostHaze;
    private final FrostTexture frostTexture;
    private final Path hexGhost;
    private long lastFrame;
    private final ColorMatrixColorFilter[] leafTints;
    private final Shader[] lensGhosts;
    private final Shader lensHalo;
    private final ParticleMotion.Sample motion;
    private final LeafFlight flight = new LeafFlight();
    private final SnowFall snowFall = new SnowFall();

    /** The six-armed crystals among the snow fall the same way. */
    private static final int MAX_CRYSTALS = 64;

    private final SnowFall crystalFall = new SnowFall();
    private final float[][] crystalSeeds = new float[MAX_CRYSTALS][];
    private final StormLight stormLight = new StormLight();
    private final Paint paint;
    private float particleVisibilityScale;
    private Bitmap petalAtlas;
    private boolean petalAttempted;
    private final SharedPreferences prefs;
    private String previous;
    private final AdaptiveQuality quality;
    private int rainCount;
    final RainGlassRenderer rainGlass;
    private final int[] rainOrder;
    private final Shader rainTrail;
    private long randomAt;
    private final Shader rayGlow;
    private float retireCutoff;
    private float retiredAt;
    private long ruleAt;
    private float sceneHeight;
    private final float[][] seeds;
    private final Shader shaftLight;
    private Bitmap snowAtlas;
    private boolean snowAttempted;
    private int snowCount;
    private final int[] snowOrder;
    private final Shader snowSoft;
    private final Shader snowSharp;

    private final Path crystal = new Path();
    private ColorMatrixColorFilter sourceVisibility;
    private final Paint spritePaint;

    /** Leaves: darkens a leaf as it turns away from the light, so it reads as a curled, solid thing. */
    private final Paint leafShade = new Paint(3);

    private final Rect spriteSource;
    private final RectF spriteTarget;
    private Bitmap stormCloud;
    private boolean stormCloudLoaded;
    private final LightningTiming.Sample strike;
    private boolean sunAttempted;
    private final Shader sunBloom;
    private final Shader sunCore;
    private final Path sunRays;
    private final Path sunShaft;
    private Bitmap sunTexture;
    private float t;
    private final WindVortex.Point vortexPoint;
    private final LongSupplier wallClock;
    private Bitmap windAtlas;
    private boolean windAttempted;
    private final LiveWind.Point windPoint;
    private final LiveWind.Timing windTiming;
    private final float[] windX;
    private final float[] windY;

    /** How long the previous effect takes to fade out after a switch. */
    private static final long RETIRE_FADE_MS = 2500L;

    /**
     * Scene width in units. A phone screen is 400 units across; a wider screen (an unfolded phone,
     * landscape) is wider in units, so effects keep their real size and fill it in greater number.
     */
    private float sceneWidth = 400.0f;

    private void frost(Canvas canvas, float f) {
        long asLong = this.wallClock.getAsLong();
        long frostEpoch = Settings.frostEpoch(this.prefs, asLong);
        float min = Math.min(1.0f, (f * 2.0f) - 0.15f) * FrostPolicy.opacity(asLong, frostEpoch);
        if (min > 0.001f
                && !this.frostTexture.draw(
                        canvas,
                        this.context,
                        this.sceneWidth,
                        this.sceneHeight,
                        min,
                        FrostPolicy.growth(asLong, frostEpoch),
                        frostEpoch)) {
            for (int i = 0; i < 4; i++) {
                canvas.save();
                canvas.translate((i & 1) * this.sceneWidth, this.sceneHeight * (i >>> 1));
                canvas.scale(1 - ((i & 1) * 2), 1 - ((i >>> 1) * 2));
                color(-1, 0.25f * min);
                this.paint.setShader(this.frostHaze);
                canvas.drawRect(0.0f, 0.0f, 90.0f, 100.0f, this.paint);
                this.paint.setShader(null);
                canvas.restore();
            }
            this.paint.setStyle(Paint.Style.FILL);
        }
    }

    private void lightning(Canvas canvas, float f) {}

    private void rain(Canvas canvas, float f, int i, float f2) {
        wind(canvas, f * 1.5625f, -i);
    }

    private void wind(Canvas canvas, float f, int i) {
        int i2 =
                Math.round(
                        ((i < 0 ? (-i) * 128 : i * 115) + 50) / 100 * (this.sceneWidth / 400.0f));
        for (int i3 = 0; i3 < i2; i3++) {
            float rnd = rnd(i3, 9);
            float f2 = (0.94f * rnd) + 0.37f;
            float f3 = this.sceneHeight * ((rnd * 0.34f) + 0.69f);
            float rnd2 = ((rnd(i3, 19) * 0.32f) + 0.41f) / f2;
            float f4 = 0.48f + rnd2;
            float wrap = wrap(this.t + (rnd(i3, 18) * f4), f4);
            if (this.t - wrap <= this.retireCutoff) {
                float rnd3 = (rnd(i3, 20) * (this.sceneWidth + 56.0f)) - 28.0f;
                float f5 = ((rnd * 0.54f) + 0.16f) * f;
                if (wrap < rnd2) {
                    float f6 = f3 * (wrap / rnd2);
                    float rnd4 = (-0.018f) - (rnd(i3, 12) * 0.08f);
                    float f7 = rnd3 + ((f6 - f3) * rnd4);
                    float rnd5 = f2 * ((rnd(i3, 21) * 23.0f) + 6.0f);
                    float f8 = (rnd * 0.5f) + 0.42f;
                    float f9 = f7 - (rnd4 * rnd5);
                    this.paint.setStrokeWidth(1.55f * f8);
                    color(-13350574, 0.27f * f5);
                    float f10 = f6 - rnd5;
                    canvas.drawLine(f9 + 0.34f, f10, f7 + 0.34f, f6, this.paint);
                    this.paint.setStrokeWidth(f8 * 1.32f);
                    color(-3416089, 0.54f * f5);
                    canvas.drawLine(f9, f10, f7, f6, this.paint);
                    color(-1181958, 1.25f * f5);
                    float f11 = rnd5 * 0.47f;
                    canvas.drawLine(f7 - (rnd4 * f11), f6 - f11, f7, f6, this.paint);
                } else {
                    float f12 = wrap - rnd2;
                    windRibbon(canvas, rnd3, f3, (i3 << 16) | ((int) (136531.25f * f12)), f5);
                    float f13 = (rnd * 0.13f) + 0.14f;
                    if (f12 < f13) {
                        float f14 = f12 / f13;
                        float f15 = 1.0f;
                        float f16 = 1.0f - f14;
                        float f17 = f5 * f16;
                        float f18 = 0.92f * f2;
                        int rnd6 = ((int) (rnd(i3, 22) * 3.0f)) + 2;
                        int i4 = 0;
                        while (i4 < rnd6) {
                            float rnd7 = (rnd(i3, i4 + 23) * 2.0f) - f15;
                            float rnd8 = ((rnd(i3, i4 + 27) * 5.0f) + 5.0f) * f2;
                            float f19 = (rnd7 * rnd8 * f14) + rnd3;
                            float f20 = f3 - (((f14 * f16) * rnd8) * 2.9f);
                            color(-13547701, f17 * 0.78f);
                            canvas.drawCircle(0.35f + f19, 0.45f + f20, f18, this.paint);
                            color(-1707274, 1.62f * f17);
                            canvas.drawCircle(f19, f20, f18, this.paint);
                            i4++;
                            f16 = f16;
                            f15 = 1.0f;
                        }
                    }
                }
            }
        }
    }

    /**
     * Heavy rain in a storm: many long, fast streaks slanting with the wind,
     * far ones thin and faint, near ones thicker; gusts sweep denser sheets
     * across the screen, and a lightning flash lights them all up.
     */
    private void downpour(Canvas canvas, float f, int n, float flash) {
        n = Math.round(n * (this.sceneWidth / 400.0f));
        this.paint.setStrokeCap(Paint.Cap.ROUND);
        float h = this.sceneHeight;
        float slant = -0.24f + 0.06f * (float) Math.sin(this.t * 0.37f);
        float lit = 1f + 1.6f * flash;
        for (int i = 0; i < n; i++) {
            float d = rnd(i, 31); // 0 far .. 1 near
            float d2 = d * d;
            float speed = h * (1.5f + 1.7f * d);
            float len = 16f + 46f * d2;
            // Nearer drops land lower on the screen (closer ground); far ones fall out of view.
            boolean lands = d > 0.35f;
            float ground =
                    lands
                            ? h
                                    * (0.66f
                                            + 0.32f * (d - 0.35f) / 0.65f
                                            + 0.04f * (rnd(i, 35) - 0.5f))
                            : h + len + 40f;
            float fall = (ground + len) / speed;
            float splash = lands ? 0.2f + 0.08f * d : 0f;
            float period = fall + splash;
            float tt = wrap(this.t + rnd(i, 33) * period, period);
            if (this.t - tt > this.retireCutoff) {
                continue;
            }
            float x0 = rnd(i, 32) * (this.sceneWidth + h * 0.3f) - 20f;
            if (tt < fall) {
                float y = tt * speed - len;
                float x = x0 + y * slant;
                // Gusts: denser sheets of rain sweeping across.
                float gust =
                        0.45f
                                + 0.55f
                                        * (0.5f
                                                + 0.5f
                                                        * (float)
                                                                Math.sin(
                                                                        x * 0.018f
                                                                                - y * 0.006f
                                                                                + this.t * 1.4f
                                                                                + rnd(i, 34)));
                float a = (0.17f + 0.42f * d2) * f * gust * lit;
                if (a <= 0.004f) {
                    continue;
                }
                this.paint.setStyle(Paint.Style.STROKE);
                this.paint.setStrokeWidth(0.6f + 1.3f * d2);
                this.paint.setColor(flash > 0.05f ? 0xFFEEF1FF : 0xFFD8E0EA);
                this.paint.setAlpha(Math.max(0, Math.min(255, (int) (Math.min(1f, a) * 255f))));
                canvas.drawLine(x - slant * len, y - len, x, y, this.paint);
            } else {
                // Splash where it hits the ground: a flat ring spreading out and a
                // small crown of droplets thrown up and falling back.
                float u = (tt - fall) / splash;
                float gx = x0 + ground * slant;
                float sc = 0.5f + 1.1f * d;
                float fade = (1f - u) * (1f - u);
                float a = (0.3f + 0.45f * d) * f * lit * fade;
                if (a <= 0.004f) {
                    continue;
                }
                int color = flash > 0.05f ? 0xFFF2F4FF : 0xFFE2E8F0;
                float rx = sc * (2f + 9f * (float) Math.sqrt(u));
                this.paint.setStyle(Paint.Style.STROKE);
                this.paint.setStrokeWidth(0.5f + 0.6f * d);
                this.paint.setColor(color);
                this.paint.setAlpha(
                        Math.max(0, Math.min(255, (int) (Math.min(1f, a * 0.8f) * 255f))));
                canvas.drawOval(
                        gx - rx, ground - rx * 0.22f, gx + rx, ground + rx * 0.22f, this.paint);
                this.paint.setStyle(Paint.Style.FILL);
                this.paint.setAlpha(Math.max(0, Math.min(255, (int) (Math.min(1f, a) * 255f))));
                int drops = 3 + (int) (rnd(i, 36) * 3f);
                for (int k = 0; k < drops; k++) {
                    float dir = (k + 0.5f) / drops * 2f - 1f + 0.25f * (rnd(i, 40 + k) - 0.5f);
                    float vx = dir * sc * (7f + 6f * rnd(i, 46 + k));
                    float vy = sc * (9f + 8f * rnd(i, 52 + k)) * (1f - 0.5f * Math.abs(dir));
                    float px = gx + vx * u;
                    float py = ground - vy * 4f * u * (1f - u);
                    canvas.drawCircle(px, py, (0.45f + 0.5f * d) * (1f - 0.4f * u), this.paint);
                }
            }
        }
        this.paint.setStyle(Paint.Style.FILL);
    }

    private void windRibbon(Canvas canvas, float f, float f2, int i, float f3) {
        float rnd = rnd(i >>> 16, 9);
        float f4 = (i & 65535) / 65535.0f;
        float f5 = ((17.0f * f4) + 1.25f) * ((0.94f * rnd) + 0.37f);
        float f6 = ((0.19f * rnd) + 0.16f) * f5;
        float f7 = 1.0f - f4;
        float f8 = f3 * f7 * ((f7 * 0.35f) + 0.8f);
        color(-13218478, 0.86f * f8);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth((0.25f * rnd) + 0.58f);
        float f9 = f - f5;
        float f10 = f2 - f6;
        float f11 = f + f5;
        float f12 = f2 + f6;
        canvas.drawOval(f9, f10 + 0.5f, f11, f12 + 0.5f, this.paint);
        color(-2232593, f8 * 0.88f);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth((rnd * 0.28f) + 0.49f);
        canvas.drawOval(f9, f10 - 0.22f, f11, f12 - 0.22f, this.paint);
        this.paint.setStyle(Paint.Style.FILL);
    }

    void draw(Canvas canvas, int i, int i2, boolean z) {
        String effect = effectNow();
        // Rain is drawn a little see-through; the storm's clouds stay solid (glass drops are
        // softened on their own).
        if (!"rain".equals(effect)) {
            render(canvas, i, i2, z);
            return;
        }
        int saveLayerAlpha = canvas.saveLayerAlpha(0.0f, 0.0f, i, i2, 179);
        try {
            render(canvas, i, i2, z);
        } finally {
            canvas.restoreToCount(saveLayerAlpha);
        }
    }

    private void clouds(Canvas canvas, float f, int i) {
        // Clear clouds only: no grey wash over the photo (it made everything look foggy).
        this.stormLight.clip(
                this.context.getAssets(), canvas, this.paint, this.sceneHeight, this.t, f, false);
    }

    /** The app's weather screen shows tall clouds; everywhere else they stay in the top 30%. */
    void setTallClouds(boolean tall) {
        this.stormLight.tallClouds = tall;
    }

    int frameDelay(int i) {
        return this.quality.delay(i);
    }

    void m30lambda$0$krweathermoodappMoodRenderer(SharedPreferences sharedPreferences, String str) {
        this.dirty = true;
        if (str == null || "transparency".equals(str)) {
            this.appearanceDirty = true;
        }
    }

    MoodRenderer(Context context) {
        this(
                context,
                new LongSupplier() {
                    @Override
                    public final long getAsLong() {
                        return SystemClock.uptimeMillis();
                    }
                });
    }

    MoodRenderer(Context context, LongSupplier longSupplier) {
        this(context, longSupplier, System::currentTimeMillis);
    }

    MoodRenderer(Context context, LongSupplier longSupplier, LongSupplier longSupplier2) {
        this.paint = new Paint(1);
        this.seeds = (float[][]) Array.newInstance((Class<?>) Float.TYPE, 256, 32);
        this.motion = new ParticleMotion.Sample();
        this.strike = new LightningTiming.Sample();
        this.airflow = new Path();
        this.sunShaft = new Path();
        this.hexGhost = new Path();
        this.rayGlow =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {-1325400588, 419427025, 16773314},
                        new float[] {0.0f, 0.28f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.sunCore =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {-1, -385876496, 1962931409, 16773304},
                        new float[] {0.0f, 0.18f, 0.48f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.shaftLight =
                new LinearGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        0.0f,
                        new int[] {-781, -905973042, 1124067763, 16770470},
                        new float[] {0.0f, 0.18f, 0.65f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.channels = new LightningGeometry();
        this.lensHalo =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {13089791, 13089791, 632268020, 1356773276, 417049984, 14464420},
                        new float[] {0.0f, 0.62f, 0.79f, 0.9f, 0.96f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.lensGhosts =
                new Shader[] {
                    new RadialGradient(
                            0.0f,
                            0.0f,
                            1.0f,
                            new int[] {1889259385, 1382854503, 10142073},
                            new float[] {0.0f, 0.62f, 1.0f},
                            Shader.TileMode.CLAMP),
                    new RadialGradient(
                            0.0f,
                            0.0f,
                            1.0f,
                            new int[] {1493161851, 1223469665, 14267523},
                            new float[] {0.0f, 0.54f, 1.0f},
                            Shader.TileMode.CLAMP),
                    new RadialGradient(
                            0.0f,
                            0.0f,
                            1.0f,
                            new int[] {1353694957, 949657556, 10134753},
                            new float[] {0.0f, 0.65f, 1.0f},
                            Shader.TileMode.CLAMP)
                };
        this.snowSharp =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {-1, -1, -419430401, 16777215},
                        new float[] {0.0f, 0.45f, 0.75f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.snowSoft =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {-100663297, -906888961, 15595519},
                        new float[] {0.0f, 0.42f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.rainTrail =
                new LinearGradient(
                        0.0f,
                        -1.0f,
                        0.0f,
                        0.0f,
                        new int[] {15265778, -2132217870, -386467591},
                        new float[] {0.0f, 0.72f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.airRibbon =
                new LinearGradient(
                        -1.0f,
                        0.0f,
                        0.0f,
                        0.0f,
                        new int[] {15661305, -386991879, 15661305},
                        new float[] {0.0f, 0.5f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.airMatrix = new Matrix();
        this.airVortex =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {15595770, -1326581510, -387057414, 15595770},
                        new float[] {0.1f, 0.33f, 0.7f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.vortexPoint = new WindVortex.Point();
        this.sunRays = new Path();
        this.bolt = new Path();
        this.forks = new Path();
        this.frostTexture = new FrostTexture();
        this.sunBloom =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        1.0f,
                        new int[] {-385875969, -1728055596, 721415089, 16769952},
                        new float[] {0.0f, 0.1f, 0.42f, 1.0f},
                        Shader.TileMode.CLAMP);
        this.frostHaze =
                new RadialGradient(
                        0.0f,
                        0.0f,
                        115.0f,
                        new int[] {1753528533, 684322047, 16777215},
                        (float[]) null,
                        Shader.TileMode.CLAMP);
        this.flashBloom =
                new RadialGradient(
                        200.0f,
                        120.0f,
                        480.0f,
                        new int[] {1625418495, 14411007},
                        (float[]) null,
                        Shader.TileMode.CLAMP);
        this.boltEvent = -1;
        this.boltHeight = -1.0f;
        this.dirty = true;
        this.cachedEffect = "petals";
        this.ruleAt = -60000L;
        this.randomAt = Long.MIN_VALUE;
        this.sceneHeight = 800.0f;
        this.changes =
                new SharedPreferences.OnSharedPreferenceChangeListener() {
                    @Override
                    public final void onSharedPreferenceChanged(
                            SharedPreferences sharedPreferences, String str) {
                        MoodRenderer.this.m30lambda$0$krweathermoodappMoodRenderer(
                                sharedPreferences, str);
                    }
                };
        this.air = new WindMotion.Sample();
        this.spriteSource = new Rect();
        this.spriteTarget = new RectF();
        this.appearanceDirty = true;
        this.cachedOpacity = 2.0f;
        this.appearanceLevel = -1;
        this.particleVisibilityScale = 1.0f;
        this.spritePaint = new Paint(3);
        this.leafShade.setColorFilter(
                new android.graphics.PorterDuffColorFilter(
                        0xFF1A0E05, android.graphics.PorterDuff.Mode.SRC_IN));
        this.leafTints = new ColorMatrixColorFilter[5];
        this.current = "";
        this.previous = "";
        this.changed = 0L;
        this.lastFrame = 0L;
        this.t = 0.0f;
        this.retiredAt = 0.0f;
        this.retireCutoff = Float.POSITIVE_INFINITY;
        this.snowOrder = new int[256];
        this.rainOrder = new int[256];
        this.snowCount = -1;
        this.rainCount = -1;
        this.billowCloud = new BillowCloudRenderer();
        this.cloud = new CloudFormation.Sample();
        this.cloudBounds = new RectF();
        this.cloudFlashFilter = new PorterDuffColorFilter(-1509889, PorterDuff.Mode.SRC_IN);
        this.windX = new float[129];
        this.windY = new float[129];
        this.windPoint = new LiveWind.Point();
        this.windTiming = new LiveWind.Timing();
        this.rainGlass = new RainGlassRenderer();
        this.context = context.getApplicationContext();
        this.quality = new AdaptiveQuality(this.context);
        this.prefs = Settings.get(context);
        this.clock = longSupplier;
        this.wallClock = longSupplier2;
        initPaths();
        for (int i4 = 0; i4 < 256; i4++) {
            for (int i5 = 0; i5 < 32; i5++) {
                double sin = Math.sin((i4 * 127.1d) + (i5 * 311.7d)) * 43758.5453d;
                this.seeds[i4][i5] = (float) (sin - Math.floor(sin));
            }
        }
        for (int k = 0; k < MAX_CRYSTALS; k++) {
            this.crystalSeeds[k] = this.seeds[255 - k].clone();
            // Always near: only there can a crystal be seen.
            this.crystalSeeds[k][7] = 0.6f + 0.3f * this.crystalSeeds[k][7];
        }
        try (InputStream open = this.context.getAssets().open("botanical-atlas.webp")) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            // Full resolution: leaves are drawn large enough to show the half-size copy's blur.
            options.inSampleSize = 1;
            this.botanicalAtlas = BitmapFactory.decodeStream(open, null, options);
        } catch (IOException e) {
            // Leaves fall back to drawn shapes.
        }
        for (int i6 = 0; i6 < 5; i6++) {
            this.leafTints[i6] = leafTint(LEAF_TINTS[i6], 1.0f);
        }
        this.prefs.registerOnSharedPreferenceChangeListener(this.changes);
    }

    /** Maple colours: crimson, orange, gold, red-orange, amber (red, green, blue gains). */
    private static final float[][] LEAF_TINTS = {
        {1.25f, 0.72f, 0.75f},
        {1.3f, 0.98f, 0.74f},
        {1.15f, 1.22f, 0.6f},
        {1.28f, 0.85f, 0.7f},
        {1.18f, 1.14f, 0.7f}
    };

    private static final float LEAF_SATURATION = 1.25f;
    private static final int[] RED_TINTS = {0, 1, 3};

    /** Petals: the flat petal drawn (atlas cell 0 or 3, -1 when not set), its side view (1 or 2) and how much of the side view shows. */
    private int petalView = -1;

    private int petalSide = 1;
    private float petalSideMix = 0.0f;
    private float petalSideFlip = 1.0f;

    /** A tint, then a saturation boost (away from grey), then the alpha gain. */
    private static ColorMatrixColorFilter leafTint(float[] t, float alphaGain) {
        float s = LEAF_SATURATION;
        float o = (1.0f - s) / 3.0f;
        float[] gain = {t[0], t[1], t[2]};
        float[] off = {24.0f, 16.0f, 2.0f};
        float[] m = new float[20];
        for (int r = 0; r < 3; r++) {
            float sum = 0.0f;
            for (int c = 0; c < 3; c++) {
                float k = o + (r == c ? s : 0.0f);
                m[r * 5 + c] = k * gain[c];
                sum += k * off[c];
            }
            m[r * 5 + 4] = sum;
        }
        m[18] = alphaGain;
        return new ColorMatrixColorFilter(m);
    }

    void close() {
        this.billowCloud.close();
        this.rainGlass.close();
        if (this.petalAtlas != null) {
            this.petalAtlas.recycle();
            this.petalAtlas = null;
        }
        if (this.moonTexture != null) {
            this.moonTexture.recycle();
            this.moonTexture = null;
            this.moonAttempted = false;
        }
        if (this.snowAtlas != null) {
            this.snowAtlas.recycle();
            this.snowAtlas = null;
        }
        if (this.windAtlas != null) {
            this.windAtlas.recycle();
            this.windAtlas = null;
        }
        if (this.sunTexture != null) {
            this.sunTexture.recycle();
            this.sunTexture = null;
        }
        this.frostTexture.close();
        this.dayCloud = null;
        this.stormCloud = null;
        if (this.ginkgoAtlas != null) {
            this.ginkgoAtlas.recycle();
            this.ginkgoAtlas = null;
        }
        if (this.botanicalAtlas != null) {
            this.botanicalAtlas.recycle();
            this.botanicalAtlas = null;
        }
        this.prefs.unregisterOnSharedPreferenceChangeListener(this.changes);
    }

    String effectName() {
        return this.cachedEffect;
    }

    void pause() {
        this.lastFrame = 0L;
        this.rainGlass.pause();
    }

    /** Effect chosen by the screen that shows this renderer (another place's weather), or null for the usual rule. */
    private volatile String forced;

    void setForced(String effect) {
        if (effect == null ? forced != null : !effect.equals(forced)) {
            forced = effect;
            dirty = true;
        }
    }

    private String effectNow() {
        String f = forced;
        return f != null ? f : Settings.effect(this.prefs);
    }

    void settle() {
        this.dirty = true;
        this.previous = "";
        this.current = effectNow();
        this.changed = this.clock.getAsLong() - 1400;
    }

    void draw(Canvas canvas, int i, int i2) {
        draw(canvas, i, i2, true);
    }

    /**
     * How the live wallpaper draws the effects over the photo: see-through
     * (70%), so the photo stays visible. Previews and tests use this too, so
     * they look the same as the phone.
     */
    void drawWallpaper(Canvas canvas, int w, int h, boolean z) {
        String effect = effectNow();
        // Petals and leaves are solid things: see-through, the sky showed through and dulled their
        // colours. The storm's clouds are solid, too: see-through they lost their dark parts.
        if ("petals".equals(effect) || "leaves".equals(effect) || "thunder".equals(effect)) {
            render(canvas, w, h, z);
            return;
        }
        int save = canvas.saveLayerAlpha(0.0f, 0.0f, w, h, 179);
        try {
            render(canvas, w, h, z);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    void drawOverlay(Canvas canvas, int i, int i2, boolean z) {
        render(canvas, i, i2, z);
    }

    boolean frostActive() {
        long asLong = this.wallClock.getAsLong();
        return Settings.amount(this.prefs) > 0
                && FrostPolicy.active(asLong, Settings.frostEpoch(this.prefs, asLong));
    }

    long nextFrostChange() {
        if (Settings.amount(this.prefs) <= 0) {
            return Long.MAX_VALUE;
        }
        long asLong = this.wallClock.getAsLong();
        long frostEpoch = Settings.frostEpoch(this.prefs, asLong);
        long nextChange = FrostPolicy.nextChange(asLong, frostEpoch);
        if (frostEpoch > 0) {
            return Math.min(
                    nextChange,
                    Math.max(
                            1L,
                            ((this.prefs.getLong("observedAt", 0L)
                                                    + FrostPolicy.MAX_OBSERVATION_AGE_MS)
                                            - asLong)
                                    + 1));
        }
        return nextChange;
    }

    private void render(Canvas canvas, int i, int i2, boolean z) {
        if (i <= 0 || i2 <= 0) {
            return;
        }
        long asLong = this.clock.getAsLong();
        long randomSlot = Settings.random(this.prefs) ? Settings.randomSlot(this.prefs) : -1L;
        if (this.dirty || asLong - this.ruleAt >= 60000 || randomSlot != this.randomAt) {
            this.randomAt = randomSlot;
            this.cachedEffect = effectNow();
            this.ruleAt = asLong;
            this.dirty = false;
        }
        float min =
                this.lastFrame == 0 ? 0.0f : Math.min((asLong - this.lastFrame) / 1000.0f, 0.25f);
        this.lastFrame = asLong;
        this.t += min * (Settings.speed(this.prefs) / 45.0f);
        canvas.save();
        float widthDp = i / android.content.res.Resources.getSystem().getDisplayMetrics().density;
        this.sceneWidth = 400.0f * Math.max(1.0f, widthDp / 411.0f);
        this.stormLight.width = this.sceneWidth;
        float f = i / this.sceneWidth;
        this.sceneHeight = i2 / f;
        canvas.scale(f, f);
        if (!z) {
            this.lastFrame = 0L;
            canvas.restore();
            return;
        }
        String str = this.cachedEffect;
        if (!str.equals(this.current)) {
            this.previous = this.current;
            this.current = str;
            this.retiredAt = this.t;
            this.changed = this.previous.isEmpty() ? asLong - 1400 : asLong;
        }
        float min2 = Math.min(1.0f, (asLong - this.changed) / 1400.0f);
        updateAppearance();
        float f2 = this.cachedOpacity;
        if (!this.previous.isEmpty()
                && ((!this.current.equals("petals") && !this.current.equals("leaves"))
                        || (!this.previous.equals("petals") && !this.previous.equals("leaves")))) {
            boolean falling = falling(this.previous);
            float outgoingLifetime = outgoingLifetime();
            float leaving = 1.0f - Math.min(1.0f, (asLong - this.changed) / (float) RETIRE_FADE_MS);
            if (falling && this.t - this.retiredAt < outgoingLifetime) {
                // What is already falling keeps moving but fades out quickly,
                // so two effects are never mixed for long.
                this.retireCutoff = this.retiredAt;
                effect(canvas, this.previous, f2 * leaving);
            } else if (min2 < 1.0f) {
                effect(canvas, this.previous, (1.0f - min2) * f2);
            }
        }
        this.retireCutoff = Float.POSITIVE_INFINITY;
        effect(canvas, this.current, min2 * f2);
        if (f2 > 0.001f && Settings.amount(this.prefs) > 0) {
            frost(canvas, f2);
        }
        canvas.restore();
    }

    private boolean falling(String str) {
        return str.equals("petals")
                || str.equals("leaves")
                || str.equals("snow")
                || str.equals("rain")
                || str.equals("thunder");
    }

    private float outgoingLifetime() {
        if (this.previous.equals("rain") || this.previous.equals("thunder")) {
            return ((this.sceneHeight + 30.0f) / 272.0f) + 1.25f;
        }
        return ParticleMotion.maxLifetime(
                this.sceneHeight,
                this.previous.equals("snow") ? 2 : this.previous.equals("leaves") ? 1 : 0);
    }

    boolean needsParticleFrames() {
        if (!"none".equals(this.cachedEffect)) {
            return true;
        }
        if (this.previous.isEmpty()) {
            return false;
        }
        if (falling(this.previous)) {
            if (this.t - this.retiredAt < outgoingLifetime()
                    && this.clock.getAsLong() - this.changed < RETIRE_FADE_MS) {
                return true;
            }
        } else if (this.clock.getAsLong() - this.changed < 1400) {
            return true;
        }
        return false;
    }

    private void updateAppearance() {
        if (this.appearanceDirty) {
            this.appearanceDirty = false;
            int transparencyLevel = Settings.transparencyLevel(this.prefs);
            if (transparencyLevel == this.appearanceLevel) {
                return;
            }
            this.appearanceLevel = transparencyLevel;
            this.cachedOpacity = Settings.effectOpacity(this.prefs);
            this.particleVisibilityScale = ((1.0f - (transparencyLevel / 100.0f)) * 0.18f) + 1.0f;
            float textureGain = Settings.textureGain(this.prefs);
            this.sourceVisibility =
                    transparencyLevel == 100
                            ? null
                            : new ColorMatrixColorFilter(
                                    new float[] {
                                        1.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        1.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        1.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        0.0f,
                                        textureGain,
                                        0.0f
                                    });
            for (int i = 0; i < 5; i++) {
                this.leafTints[i] = leafTint(LEAF_TINTS[i], textureGain);
            }
        }
    }

    private void color(int i, float f) {
        this.paint.setShader(null);
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(i);
        this.paint.setAlpha(Math.max(0, Math.min(255, (int) (f * 255.0f))));
    }

    private float rnd(int i, int i2) {
        float v = this.seeds[i & 255][i2 & 31];
        int copy = (i >>> 8) & 1023;
        if (copy == 0) {
            return v;
        }
        // Beyond 256 pieces (wide screens): the same seeds, shifted, so no two pieces coincide.
        v += copy * 0.618034f;
        return v - (float) Math.floor(v);
    }

    private float wrap(float f, float f2) {
        return ((f % f2) + f2) % f2;
    }

    private void effect(Canvas canvas, String str, float f) {
        if (f <= 0.001f) {
            return;
        }
        int effectValue = Settings.effectValue(this.prefs, "amount", str);
        int amount = this.quality.amount(EffectDensity.strength(effectValue));
        if (amount == 0) {
            return;
        }
        int max = Math.max(1, Math.round(amount * 0.9f));
        float min =
                (Math.min(
                                        this.prefs.getBoolean("auto", true)
                                                ? this.prefs.getFloat("wind", 0.0f)
                                                : 2.0f,
                                        20.0f)
                                * 3.0f)
                        + 5.0f;
        switch (str) {
            case "cloud":
                clouds(canvas, f, amount);
                break;
            case "frost":
            case "none":
                // Frost is drawn by frost(); "none" draws nothing.
                break;
            case "snow":
                // The same overcast clouds as 흐림, with the snowfall drawn over them.
                clouds(canvas, f, amount);
                botanicals(
                        canvas,
                        "snow",
                        f,
                        Math.round(max * 1.6f * (this.sceneWidth / 400.0f)),
                        false);
                crystalFlakes(canvas, f, amount);
                break;
            case "rain":
                // An overcast sky (the same clouds as 흐림) drifting above the rain.
                clouds(canvas, f, amount);
                wind(canvas, f * 1.5625f, -(max * 2));
                // Drops running down the window glass.
                if (Float.isInfinite(this.retireCutoff)) {
                    glassRain(canvas, -f, EffectDensity.glass(Math.round(effectValue * 0.5f)));
                }
                break;
            case "sun":
                if (isNight()) {
                    moon(canvas, f);
                } else {
                    sun(canvas, f, amount);
                }
                break;
            case "thunder":
                LightningTiming.sample(this.t, this.strike);
                this.stormLight.overcast(canvas, this.paint, this.sceneHeight, this.t, f, true);
                this.stormLight.clip(
                        this.context.getAssets(),
                        canvas,
                        this.paint,
                        this.sceneHeight,
                        this.t,
                        f,
                        true);
                this.stormLight.lightning(canvas, this.paint, this.sceneHeight, this.t, f);
                // Downpour: slanting sheets of rain, lit up by the lightning.
                downpour(canvas, f, 140 + Math.round(amount * 2.2f), this.stormLight.flash());
                if (Float.isInfinite(this.retireCutoff)) {
                    // Drops on the glass are nearest of all: drawn last, as see-through as before.
                    glassRain(
                            canvas,
                            -f * 0.56f,
                            EffectDensity.glass(Math.round(effectValue * 0.8f)));
                }
                break;
            default:
                // Petals and leaves: on a phone (scene width up to 540, as before) the old look is
                // kept as it was.
                // On a wide screen (unfolded) they keep their natural size and detail: the scene is
                // not stretched, and the count grows with the screen area instead.
                float k = this.sceneWidth / 400.0f;
                // A clear sky behind them: the same sunlight as 맑음 by day, the moon at night.
                if (isNight()) {
                    moon(canvas, f);
                } else {
                    int sunAmount =
                            this.quality.amount(
                                    EffectDensity.strength(
                                            Settings.effectValue(this.prefs, "amount", "sun")));
                    if (sunAmount > 0) {
                        sun(canvas, f, sunAmount);
                    }
                }
                // Leaves: the slider's full amount is what 50% used to be (the range scaled down by
                // half).
                int botanicalAmount = this.quality.amount(effectValue);
                if ("leaves".equals(str)) {
                    botanicalAmount = Math.round(botanicalAmount * 0.5f);
                }
                if (k <= 1.35f) {
                    float sw = this.sceneWidth;
                    float sh = this.sceneHeight;
                    canvas.save();
                    canvas.scale(k, k);
                    this.sceneWidth = 400.0f;
                    this.sceneHeight = sh / k;
                    try {
                        botanicals(
                                canvas,
                                str,
                                f,
                                Math.min(
                                        256,
                                        Math.round(
                                                EffectDensity.botanicals(botanicalAmount) * 1.7f)),
                                false);
                    } finally {
                        this.sceneWidth = sw;
                        this.sceneHeight = sh;
                        canvas.restore();
                    }
                } else {
                    float areaRatio =
                            Math.max(
                                    1.0f, (this.sceneWidth * this.sceneHeight) / (400.0f * 800.0f));
                    botanicals(
                            canvas,
                            str,
                            f,
                            Math.min(
                                    256,
                                    Math.round(
                                            EffectDensity.botanicals(botanicalAmount)
                                                    * 1.7f
                                                    * areaRatio)),
                            false);
                }
                break;
        }
    }

    /** Four golden ginkgo leaves (2x2, stem down). */
    private Bitmap ginkgoAtlas;

    private boolean ginkgoAttempted;

    private Bitmap readAtlas(String str) {
        return readAtlas(str, 2);
    }

    private Bitmap readAtlas(String str, int sample) {
        try (InputStream open = this.context.getAssets().open(str)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeStream(open, null, options);
        } catch (IOException e) {
            return null;
        }
    }

    private void loadSeasonTextures(boolean z, boolean z2) {
        if (z2 && !this.ginkgoAttempted) {
            this.ginkgoAttempted = true;
            this.ginkgoAtlas = readAtlas("ginkgo-atlas.webp", 1);
        }
        if (z || z2 || this.petalAttempted) {
            return;
        }
        this.petalAttempted = true;
        this.petalAtlas = readAtlas("petals-photo-atlas.webp", 1);
    }

    private void drawSprite(Canvas canvas, Bitmap bitmap, int i, float f, float f2, float f3) {
        drawSprite(canvas, bitmap, i, f, f2, f3, false);
    }

    private void drawSprite(
            Canvas canvas, Bitmap bitmap, int i, float f, float f2, float f3, boolean curled) {
        int width = bitmap.getWidth() / 2;
        int height = bitmap.getHeight() / 2;
        int i2 = i % 2;
        int i3 = i / 2;
        this.spriteSource.set(i2 * width, i3 * height, (i2 + 1) * width, (i3 + 1) * height);
        this.spriteTarget.set((-f) / 2.0f, (-f2) / 2.0f, f / 2.0f, f2 / 2.0f);
        this.spritePaint.setColorFilter(this.sourceVisibility);
        this.spritePaint.setAlpha(Math.round(Math.max(0.0f, Math.min(1.0f, f3)) * 255.0f));
        if (curled) {
            drawCurled(canvas, bitmap, this.spritePaint);
        } else {
            canvas.drawBitmap(bitmap, this.spriteSource, this.spriteTarget, this.spritePaint);
        }
    }

    private static final float SOFT_TILT_REST = 0.3f;
    private static final float[] PETAL_CURLS = {1.0f, 1.3f, 1.5f};
    private static final float[] PETAL_SLIMS = {1.0f, 0.86f, 1.0f, 0.74f};
    private static final float SOFT_TILT = 0.8f;
    private static final int CURL_STRIPS = 10;

    /** How far the petal or leaf being drawn leans away from us (radians) and how much it is curled. */
    private float curlTilt;

    private float curlBend;
    private final Rect curlSource = new Rect();
    private final RectF curlTarget = new RectF();
    private final Matrix curlMatrix = new Matrix();
    private final float[] curlValues = new float[9];

    /**
     * Draws the picture in spriteSource into spriteTarget as a thin curled sheet, not a
     * flat card: curled across (like a cupped petal or a dried leaf) and leaning away
     * from us by curlTilt. Seen leaning, the curl shows as a soft arc where a flat card
     * would show a straight strip. Drawn as narrow strips, each sheared to follow the curve.
     */
    private void drawCurled(Canvas canvas, Bitmap atlas, Paint paint) {
        float k = Math.max(0.05f, this.curlBend);
        float halfW = this.spriteTarget.width() / 2.0f;
        float halfH = this.spriteTarget.height() / 2.0f;
        float cx = this.spriteTarget.centerX();
        float cy = this.spriteTarget.centerY();
        float cos = (float) Math.cos(this.curlTilt);
        float sin = (float) Math.sin(this.curlTilt);
        // The curl's mean height, taken off so the picture stays centred.
        float mean = (1.0f - (float) Math.sin(k) / k) / k;
        int sw = this.spriteSource.width();
        for (int c = 0; c < CURL_STRIPS; c++) {
            float u0 = -1.0f + 2.0f * c / CURL_STRIPS;
            float u1 = -1.0f + 2.0f * (c + 1) / CURL_STRIPS;
            float x0 = halfW * (float) Math.sin(k * u0) / k;
            float x1 = halfW * (float) Math.sin(k * u1) / k;
            float y0 = -halfH * sin * ((1.0f - (float) Math.cos(k * u0)) / k - mean);
            float y1 = -halfH * sin * ((1.0f - (float) Math.cos(k * u1)) / k - mean);
            int s0 = this.spriteSource.left + Math.round((float) sw * c / CURL_STRIPS);
            // One source pixel of overlap hides the seams between strips.
            int s1 =
                    Math.min(
                            this.spriteSource.right,
                            this.spriteSource.left
                                    + Math.round((float) sw * (c + 1) / CURL_STRIPS)
                                    + 1);
            float over = (x1 - x0) * (s1 - s0) / Math.max(1.0f, (float) sw / CURL_STRIPS);
            this.curlSource.set(s0, this.spriteSource.top, s1, this.spriteSource.bottom);
            this.curlTarget.set(0.0f, -halfH, over, halfH);
            // x' = x0 + x, y' = y * cos + y0 + slope * x
            this.curlValues[0] = 1.0f;
            this.curlValues[1] = 0.0f;
            this.curlValues[2] = cx + x0;
            this.curlValues[3] = (y1 - y0) / Math.max(0.001f, x1 - x0);
            this.curlValues[4] = cos;
            this.curlValues[5] = cy + y0;
            this.curlValues[6] = 0.0f;
            this.curlValues[7] = 0.0f;
            this.curlValues[8] = 1.0f;
            this.curlMatrix.setValues(this.curlValues);
            canvas.save();
            canvas.concat(this.curlMatrix);
            canvas.drawBitmap(atlas, this.curlSource, this.curlTarget, paint);
            canvas.restore();
        }
    }

    /**
     * Shade on a turning leaf: the more it tilts away (the thinner it looks), the
     * less light its face catches; its back is a little darker still.
     */
    private void shadeLeaf(Canvas canvas, Bitmap atlas) {
        float tilt = 1.0f - Math.min(1.0f, Math.abs(this.motion.scaleY));
        float shade = 0.55f * tilt + (this.motion.scaleY < 0.0f ? 0.12f : 0.0f);
        if (shade <= 0.01f) {
            return;
        }
        this.leafShade.setAlpha(Math.round(Math.min(0.5f, shade) * this.spritePaint.getAlpha()));
        drawCurled(canvas, atlas, this.leafShade);
    }

    private int[] depthOrder(boolean z, int i) {
        int[] iArr = z ? this.snowOrder : this.rainOrder;
        if ((z ? this.snowCount : this.rainCount) == i) {
            return iArr;
        }
        char c = z ? (char) 7 : '\t';
        for (int i2 = 0; i2 < i; i2++) {
            int i3 = i2;
            while (i3 > 0) {
                int i4 = i3 - 1;
                if (this.seeds[iArr[i4]][c] <= this.seeds[i2][c]) {
                    break;
                }
                iArr[i3] = iArr[i4];
                i3--;
            }
            iArr[i3] = i2;
        }
        if (z) {
            this.snowCount = i;
        } else {
            this.rainCount = i;
        }
        return iArr;
    }

    private void botanicals(Canvas canvas, String str, float f, int i, boolean z) {
        int i2;
        int i3;
        boolean equals = str.equals("snow");
        boolean equals2 = str.equals("leaves");
        loadSeasonTextures(equals, equals2);
        int min = Math.min(256, i);
        Shader shader = null;
        int i4 = 1;
        int[] depthOrder = equals ? depthOrder(true, min) : null;
        if (equals) {
            this.snowFall.advance(this.t, min, this.sceneWidth, this.sceneHeight, this.seeds);
        }
        if (!equals && Float.isInfinite(this.retireCutoff)) {
            this.flight.advance(
                    this.t, min, this.sceneWidth, this.sceneHeight, equals2, 1.0f, this.seeds);
        }
        int i5 = 0;
        while (i5 < min) {
            int i6 = equals ? depthOrder[i5] : i5;
            if (equals) {
                // Gravity and the wind move it (see SnowFall).
                this.snowFall.place(i6, this.seeds[i6], this.motion);
            } else {
                ParticleMotion.sample(
                        this.t,
                        this.sceneHeight,
                        i6,
                        this.seeds[i6],
                        equals2 ? i4 : 0,
                        z,
                        this.motion);
                // Spread across a wider scene (sample() works in 400 units).
                this.motion.x *= this.sceneWidth / 400.0f;
            }
            this.petalView = -1;
            this.curlTilt = (float) Math.acos(Math.max(-1.0f, Math.min(1.0f, this.motion.scaleY)));
            this.curlBend = 0.0f;
            if (!equals && Float.isInfinite(this.retireCutoff)) {
                // Gravity and the wind move it (see LeafFlight).
                this.flight.place(i6, this.motion);
                // Soft, thin things do not flip like a card: it leans over, gently, and comes
                // back (never edge-on, never showing a flat back), always seen a little from the
                // side.
                this.curlTilt = SOFT_TILT_REST + SOFT_TILT * (float) Math.sin(this.flight.turn(i6));
                this.motion.scaleY = (float) Math.cos(this.curlTilt);
                // How much it is curled: its own, flexing a little as it leans.
                this.curlBend =
                        ((equals2 ? 0.95f : 0.75f) + 0.45f * rnd(i6, 21))
                                * (1.0f
                                        + 0.22f
                                                * (float)
                                                        Math.sin(
                                                                1.3f * this.flight.turn(i6)
                                                                        + 6.2832f * rnd(i6, 22)));
                if (!equals2) {
                    // Petals differ: a third are curled as before, a third 30% more, a third 50%
                    // more.
                    this.curlBend =
                            Math.min(1.9f, this.curlBend * PETAL_CURLS[Math.floorMod(i6, 3)]);
                }
                float turn = this.motion.scaleY;
                // A leaf has no side picture: it never gets thinner than 40% (no paper strips).
                // A petal may, as its side view takes over (below).
                float thinnest = equals2 ? 0.6f : 0.12f;
                this.motion.scaleY =
                        Math.abs(turn) < thinnest ? (turn < 0.0f ? -thinnest : thinnest) : turn;
                this.petalSideFlip = Math.sin(this.flight.turn(i6)) < 0.0d ? -1.0f : 1.0f;
                // A petal is always one of the two flat petals (1 and 4). As it turns
                // edge-on, it briefly shows how it looks from the side (2 or 3), fading
                // in around the thinnest moment and out again.
                this.petalView = Math.floorMod(i6 + this.motion.generation, 2) == 0 ? 0 : 3;
                this.petalSide = Math.floorMod(i6, 2) == 0 ? 1 : 2;
                float edge = Math.max(0.0f, Math.min(1.0f, (0.45f - Math.abs(turn)) / 0.33f));
                this.petalSideMix = edge * edge * (3.0f - 2.0f * edge);
            }
            // Petals and leaves: half as large again as before.
            if (!equals) {
                this.motion.size *= 1.5f;
            }
            if (this.motion.born > this.retireCutoff) {
                i2 = i5;
                i3 = 1;
            } else if (this.motion.fade <= 0.001f) {
                i2 = i5;
                i3 = 1;
            } else {
                canvas.save();
                canvas.translate(this.motion.x, this.motion.y);
                canvas.rotate(this.motion.angle);
                canvas.scale(this.particleVisibilityScale, this.particleVisibilityScale);
                if (!equals) {
                    if (!equals2 && this.petalAtlas != null) {
                        int floorMod =
                                this.petalView >= 0
                                        ? this.petalView
                                        : Math.floorMod((this.motion.generation * 3) + i6, 4);
                        float rnd2 = this.motion.size * ((rnd(i6, 28) * 0.28f) + 1.03f);
                        i2 = i5;
                        float alpha = Math.min(1.0f, 1.2f * f) * this.motion.fade;
                        float side = this.petalView >= 0 ? this.petalSideMix : 0.0f;
                        canvas.save();
                        canvas.scale(this.motion.scaleX, 1.0f);
                        // Petals differ in shape too: some as they are, some a little longer, some
                        // long and slim.
                        float slim = PETAL_SLIMS[Math.floorMod(i6 / 3 + i6, 4)];
                        if (side < 1.0f)
                            drawSprite(
                                    canvas,
                                    this.petalAtlas,
                                    floorMod,
                                    rnd2 * slim,
                                    rnd2,
                                    alpha * (1.0f - side),
                                    true);
                        canvas.restore();
                        if (side > 0.0f) {
                            // The side view is already a turned petal: drawn without squashing.
                            canvas.scale(this.motion.scaleX, 0.9f * this.petalSideFlip);
                            drawSprite(
                                    canvas,
                                    this.petalAtlas,
                                    this.petalSide,
                                    rnd2,
                                    rnd2,
                                    alpha * side);
                        }
                        i3 = 1;
                    } else {
                        i2 = i5;
                        // One in five leaves (half as many as before), fixed per leaf, so the mix
                        // stays even on screen.
                        boolean ginkgo = equals2 && Math.floorMod(i6, 5) < 1;
                        if (ginkgo && this.ginkgoAtlas != null) {
                            // 가을: about two in five leaves are golden ginkgo leaves.
                            canvas.scale(this.motion.scaleX, 1.0f);
                            Bitmap atlas = this.ginkgoAtlas;
                            int cell = Math.floorMod(i6 + this.motion.generation, 4);
                            int gw = atlas.getWidth() / 2;
                            int gh = atlas.getHeight() / 2;
                            this.spriteSource.set(
                                    (cell % 2) * gw,
                                    (cell / 2) * gh,
                                    (cell % 2 + 1) * gw,
                                    (cell / 2 + 1) * gh);
                            // The leaf fills about three quarters of its cell.
                            float half = this.motion.size * 0.7f;
                            this.spriteTarget.set(-half, -half, half, half);
                            this.spritePaint.setColorFilter(this.sourceVisibility);
                            this.spritePaint.setAlpha(
                                    Math.round(
                                            Math.min(1.0f, 1.28f * f) * 255.0f * this.motion.fade));
                            drawCurled(canvas, atlas, this.spritePaint);
                            shadeLeaf(canvas, atlas);
                            i3 = 1;
                        } else if (this.botanicalAtlas != null) {
                            canvas.scale(this.motion.scaleX, 1.0f);
                            int variant =
                                    equals2 ? LeafMix.variant(i6, this.motion.generation) : i6 % 2;
                            Bitmap atlas = this.botanicalAtlas;
                            int width = atlas.getWidth() / 2;
                            int height = atlas.getHeight() / 2;
                            float f2 = this.motion.size;
                            i3 = 1;
                            this.spriteSource.set(
                                    variant * width,
                                    (equals2 ? 1 : 0) * height,
                                    (variant + 1) * width,
                                    ((equals2 ? 1 : 0) + 1) * height);
                            float f3 = (-f2) / 2.0f;
                            float f4 = f2 / 2.0f;
                            this.spriteTarget.set(f3, f3, f4, f4);
                            this.spritePaint.setAlpha(
                                    Math.round(
                                            Math.min(1.0f, (equals2 ? 1.28f : 1.0f) * f)
                                                    * 255.0f
                                                    * this.motion.fade));
                            // The red maple only takes the red tints: the yellow ones mottle it
                            // with orange blotches.
                            int tint = Math.floorMod(i6 + this.motion.generation, 5);
                            if (variant == 0) tint = RED_TINTS[tint % RED_TINTS.length];
                            this.spritePaint.setColorFilter(
                                    equals2 ? this.leafTints[tint] : this.sourceVisibility);
                            drawCurled(canvas, atlas, this.spritePaint);
                            if (equals2) shadeLeaf(canvas, atlas);
                        } else {
                            i3 = 1;
                        }
                    }
                } else {
                    // 함박눈: each flake is a soft, irregular clump of crystals.
                    // Far flakes are small and faint; middle ones are crisp;
                    // the nearest are large and out of focus (soft, see-through),
                    // the way a camera or the eye sees snow right in front.
                    i2 = i5;
                    i3 = 1;
                    if (!this.motion.landed) {
                        // Only far and middle distances: very close, very large flakes looked
                        // unnatural.
                        float near =
                                Math.min(0.72f, GroundPerspective.projected(this.motion.depth));
                        boolean defocused = false;
                        float base = this.motion.size * 0.42f * (0.45f + near * 1.5f);
                        float alpha =
                                Math.min(1.0f, f * 1.25f)
                                        * this.motion.fade
                                        * (0.3f + near * 0.85f);
                        canvas.scale(base, base * this.motion.scaleY);
                        this.paint.setShader(
                                defocused || near < 0.3f ? this.snowSoft : this.snowSharp);
                        this.paint.setColor(-1);
                        this.paint.setStyle(Paint.Style.FILL);
                        // Three overlapping puffs make an uneven outline.
                        for (int k = 0; k < 3; k++) {
                            float ox = k == 0 ? 0.0f : (rnd(i6, 10 + k) - 0.5f) * 0.9f;
                            float oy = k == 0 ? 0.0f : (rnd(i6, 13 + k) - 0.5f) * 0.9f;
                            float rr = k == 0 ? 1.0f : 0.55f + rnd(i6, 16 + k) * 0.35f;
                            this.paint.setAlpha(
                                    Math.max(
                                            0,
                                            Math.min(
                                                    255,
                                                    Math.round(
                                                            alpha
                                                                    * (k == 0 ? 1.0f : 0.8f)
                                                                    * 255.0f))));
                            canvas.save();
                            canvas.translate(ox, oy);
                            canvas.scale(rr, rr);
                            canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
                            canvas.restore();
                        }
                        this.paint.setShader(null);
                    }
                }
                canvas.restore();
            }
            i5 = i2 + 1;
            i4 = i3;
            shader = null;
        }
        this.paint.setStyle(Paint.Style.FILL);
    }

    /**
     * The few flakes near enough to show their six-armed crystal. They fall and
     * slowly turn like the rest of the snow (see SnowFall).
     */
    private void crystalFlakes(Canvas canvas, float f, int amount) {
        int count =
                Math.min(
                        MAX_CRYSTALS,
                        Math.round(Math.min(8, 3 + amount / 20) * (this.sceneWidth / 400.0f)));
        this.crystalFall.advance(
                this.t, count, this.sceneWidth, this.sceneHeight, this.crystalSeeds);
        Paint.Style oldStyle = this.paint.getStyle();
        for (int k = 0; k < count; k++) {
            this.crystalFall.place(k, this.crystalSeeds[k], this.motion);
            // While snow is giving way to another effect, no new flake comes in.
            if (this.motion.born > this.retireCutoff) {
                continue;
            }
            float size = 5.5f + rnd(k * 7919 + this.motion.generation * 104729, 43) * 6.0f;
            canvas.save();
            canvas.translate(this.motion.x, this.motion.y);
            canvas.rotate(this.motion.angle);
            canvas.scale(size, size);
            // Soft glow behind the crystal.
            color(-1, Math.min(1.0f, f) * 0.35f);
            this.paint.setStyle(Paint.Style.FILL);
            this.paint.setShader(this.snowSoft);
            canvas.drawCircle(0.0f, 0.0f, 0.9f, this.paint);
            this.paint.setShader(null);
            // Six arms with side branches.
            color(-1, Math.min(1.0f, f * 1.2f) * 0.8f);
            this.paint.setStyle(Paint.Style.STROKE);
            this.paint.setStrokeCap(Paint.Cap.ROUND);
            this.paint.setStrokeWidth(0.11f);
            crystal.reset();
            for (int arm = 0; arm < 6; arm++) {
                double a = Math.toRadians(arm * 60 - 90);
                float cx = (float) Math.cos(a);
                float cy = (float) Math.sin(a);
                crystal.moveTo(0.0f, 0.0f);
                crystal.lineTo(cx, cy);
                for (float b : new float[] {0.45f, 0.72f}) {
                    float len = b < 0.6f ? 0.32f : 0.22f;
                    for (int side = -1; side <= 1; side += 2) {
                        double ba = a + side * Math.toRadians(45);
                        crystal.moveTo(cx * b, cy * b);
                        crystal.lineTo(
                                cx * b + (float) Math.cos(ba) * len,
                                cy * b + (float) Math.sin(ba) * len);
                    }
                }
            }
            canvas.drawPath(crystal, this.paint);
            canvas.restore();
        }
        this.paint.setStyle(oldStyle);
    }

    private void drawCloudSprite(Canvas canvas, float f, int i, boolean z, float f2) {
        if (z && !this.stormCloudLoaded) {
            this.stormCloudLoaded = true;
            this.stormCloud = readAtlas("cloud-billow-storm.webp");
        }
        if (!z && !this.dayCloudLoaded) {
            this.dayCloudLoaded = true;
            this.dayCloud = readAtlas("cloud-billow-day.webp");
        }
        Bitmap bitmap = z ? this.stormCloud : this.dayCloud;
        if (bitmap == null) {
            return;
        }
        float f3 = (i * 0.004f) + 0.8f;
        float f4 = f3 * this.sceneWidth;
        float max =
                (this.sceneHeight * f3)
                        / Math.max(0.76f, Math.min(1.26f, this.sceneHeight / 580.0f));
        this.cloudBounds.set(
                (this.sceneWidth - f4) * 0.5f,
                (this.sceneHeight - max) * 0.5f,
                (f4 + this.sceneWidth) * 0.5f,
                (this.sceneHeight + max) * 0.5f);
        this.spritePaint.setColorFilter(null);
        this.spritePaint.setAlpha(Math.round(Math.min(1.0f, f) * 255.0f));
        canvas.drawBitmap(bitmap, (Rect) null, this.cloudBounds, this.spritePaint);
        if (f2 > 0.005f) {
            this.spritePaint.setColorFilter(this.cloudFlashFilter);
            this.spritePaint.setAlpha(Math.round(Math.min(1.0f, f * f2 * 0.7f) * 255.0f));
            canvas.drawBitmap(bitmap, (Rect) null, this.cloudBounds, this.spritePaint);
            this.spritePaint.setColorFilter(null);
        }
    }

    void setRainBackground(Bitmap bitmap, float f, float f2, float f3) {
        this.rainGlass.setBackground(bitmap, f, f2, f3);
    }

    private void glassRain(Canvas canvas, float f, int i) {
        this.rainGlass.draw(canvas, this.sceneWidth, this.sceneHeight, this.t, f, i);
    }

    private void initPaths() {
        for (int i = 0; i < 6; i++) {
            double d = (float) (((i * 3.141592653589793d) / 3.0d) + 0.5235987755982988d);
            float cos = (float) Math.cos(d);
            float sin = (float) Math.sin(d);
            Path path = this.hexGhost;
            if (i == 0) {
                path.moveTo(cos, sin);
            } else {
                path.lineTo(cos, sin);
            }
        }
        this.hexGhost.close();
        this.sunShaft.moveTo(0.0f, -0.025f);
        this.sunShaft.lineTo(0.05f, -0.45f);
        this.sunShaft.lineTo(1.0f, 0.0f);
        this.sunShaft.lineTo(0.05f, 0.45f);
        this.sunShaft.close();
        for (int i2 = 0; i2 < 24; i2++) {
            double d2 = (i2 * 3.141592653589793d) / 12.0d;
            int i3 = i2 % 3;
            float f = i3 == 0 ? 185 : ((i2 % 4) * 22) + 75;
            float f2 = i3 == 0 ? 2.1f : 0.85f;
            float cos2 = (float) Math.cos(d2);
            float sin2 = (float) Math.sin(d2);
            this.sunRays.moveTo((-sin2) * f2, cos2 * f2);
            this.sunRays.lineTo(cos2 * f, f * sin2);
            this.sunRays.lineTo(sin2 * f2, (-cos2) * f2);
            this.sunRays.close();
        }
    }

    /** The sun itself (not the lens flares) is kept softer so the photo is not washed out. */
    private static final float SUN_GLOW = 0.62f;

    private static final float SUN_CORE = 0.8f;
    private static final float SUN_BLOOM_SIZE = 0.8f;

    /** How far the sun drifts each way (scene units, 400 = phone width); the flares follow it. */
    private static final float SUN_SWAY_X = 32.0f;

    private static final float SUN_SWAY_Y = 25.0f;

    private long nightCheckedAt = Long.MIN_VALUE;
    private boolean night;
    private Shader moonHalo;
    private Bitmap moonTexture;
    private boolean moonAttempted;
    private final RectF moonTarget = new RectF();

    /** The halo breathes: one second spreading, one second drawing back (real time, whatever the speed setting). */
    private static final long MOON_BREATH_MS = 2000L;

    private static final float MOON_BREATH_SPREAD = 0.10f;
    private static final float MOON_BREATH_GLOW = 0.12f;

    /** The drawn moon fills this share of its picture (the rest is a clear margin). */
    private static final float MOON_DISC_SHARE = 0.94f;

    private final Path moonDisc = new Path();

    /** Night = before sunrise or after sunset at the saved place (KST fallback: 19:00-06:00 without a place). */
    private boolean isNight() {
        long now = this.wallClock.getAsLong();
        if (now - this.nightCheckedAt < 30000L && this.nightCheckedAt != Long.MIN_VALUE) {
            return this.night;
        }
        this.nightCheckedAt = now;
        java.time.ZonedDateTime at = java.time.Instant.ofEpochMilli(now).atZone(KmaLogic.KST);
        boolean result = at.getHour() >= 19 || at.getHour() < 6;
        if (this.prefs.contains("lat")) {
            java.time.ZonedDateTime[] sun =
                    SunTimes.of(
                            at.toLocalDate(),
                            this.prefs.getFloat("lat", 0.0f),
                            this.prefs.getFloat("lon", 0.0f),
                            KmaLogic.KST);
            if (sun != null) {
                result = at.isBefore(sun[0]) || !at.isBefore(sun[1]);
            }
        }
        this.night = result;
        return result;
    }

    /** A pale moon with a soft cool halo and faint seas, in the sun's place. */
    private void moon(Canvas canvas, float f) {
        if (this.moonHalo == null) {
            // Brightest at the moon's rim, falling off fast, with a wide faint veil around it (rim
            // at 1/6 of the radius).
            this.moonHalo =
                    new RadialGradient(
                            0.0f,
                            0.0f,
                            1.0f,
                            new int[] {
                                0x90DCE6FF,
                                0x90DCE6FF,
                                0x83DCE6FF,
                                0x5CDCE6FF,
                                0x3BDCE6FF,
                                0x22DCE6FF,
                                0x17DCE6FF,
                                0x10DCE6FF,
                                0x07DCE6FF,
                                0x03DCE6FF,
                                0x00DCE6FF
                            },
                            new float[] {
                                0.0f, 0.158f, 0.167f, 0.2f, 0.25f, 0.333f, 0.417f, 0.5f, 0.667f,
                                0.833f, 1.0f
                            },
                            Shader.TileMode.CLAMP);
        }
        if (!this.moonAttempted) {
            this.moonAttempted = true;
            try (InputStream open = this.context.getAssets().open("moon.webp")) {
                this.moonTexture = BitmapFactory.decodeStream(open);
            } catch (IOException e) {
                // Missing picture: the moon is drawn from shapes only.
            }
        }
        // The moon stays still: only its halo breathes.
        float x = this.sceneWidth - 78.0f;
        float y = 92.0f;
        float breath =
                (float)
                        Math.sin(
                                6.2832d
                                        * (this.clock.getAsLong() % MOON_BREATH_MS)
                                        / MOON_BREATH_MS);
        float glow = 1.0f - MOON_BREATH_GLOW + MOON_BREATH_GLOW * breath;
        float r = 68.0f;
        canvas.save();
        canvas.translate(x, y);
        canvas.save();
        float halo = r * 6.0f * (1.0f + MOON_BREATH_SPREAD * breath);
        canvas.scale(halo, halo);
        color(-1, Math.min(1.0f, 1.4f * f) * glow);
        this.paint.setShader(this.moonHalo);
        canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
        canvas.restore();
        if (this.moonTexture != null && !this.moonTexture.isRecycled()) {
            this.paint.setShader(null);
            color(-1, Math.min(1.0f, 1.8f * f));
            this.paint.setFilterBitmap(true);
            float half = r / MOON_DISC_SHARE;
            this.moonTarget.set(-half, -half, half, half);
            canvas.drawBitmap(this.moonTexture, null, this.moonTarget, this.paint);
            canvas.restore();
            return;
        }
        this.moonDisc.rewind();
        this.moonDisc.addCircle(0.0f, 0.0f, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(this.moonDisc);
        color(0xFFF1EEDC, Math.min(1.0f, 1.8f * f) * 0.95f);
        canvas.drawCircle(0.0f, 0.0f, r, this.paint);
        // Seas and craters: soft grey-brown patches.
        float[][] spots = {
            {-10f, -9f, 11f, 8f},
            {7f, -14f, 8f, 6f},
            {9f, 6f, 12f, 9f},
            {-14f, 10f, 7f, 6f},
            {-1f, 0f, 6f, 5f},
            {16f, -3f, 5f, 4f}
        };
        for (float[] sp : spots) {
            color(0xFF9AA0A8, 0.30f * f);
            canvas.drawOval(sp[0] - sp[2], sp[1] - sp[3], sp[0] + sp[2], sp[1] + sp[3], this.paint);
        }
        // Lit from the upper right: the lower left edge falls into shadow.
        this.paint.setShader(
                new RadialGradient(
                        0.28f * r,
                        -0.28f * r,
                        1.5f * r,
                        new int[] {0x00000000, 0x00000000, 0x66202A40},
                        new float[] {0.0f, 0.55f, 1.0f},
                        Shader.TileMode.CLAMP));
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(0xFFFFFFFF);
        this.paint.setAlpha(Math.round(255.0f * Math.min(1.0f, f)));
        canvas.drawCircle(0.0f, 0.0f, r, this.paint);
        canvas.restore();
        canvas.restore();
        this.paint.setShader(null);
    }

    private void sun(Canvas canvas, float f, int i) {
        if (!this.sunAttempted) {
            this.sunAttempted = true;
            try (InputStream open = this.context.getAssets().open("sun-glare.webp")) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 2;
                this.sunTexture = BitmapFactory.decodeStream(open, null, options);
            } catch (IOException e) {
                // Missing texture: the sun is drawn from shaders only.
            }
        }
        float sin = (((float) Math.sin(this.t * 0.31f)) * SUN_SWAY_X) + this.sceneWidth - 66.0f;
        float sin2 = (((float) Math.sin(this.t * 0.43f)) * SUN_SWAY_Y) + 38.0f;
        float pow = (float) Math.pow(Math.max(0.0d, Math.sin((this.t * 1.65f) + 0.35f)), 10.0d);
        float f4 = i;
        float sin3 =
                ((((float) Math.sin(this.t * 1.05f)) * 0.18f)
                                + 0.78f
                                + (((float) Math.sin((this.t * 2.25f) + 1.4f)) * 0.12f)
                                + (0.26f * pow))
                        * ((0.0069f * f4) + 0.62f);
        canvas.save();
        canvas.translate(sin, sin2);
        float sin4 =
                ((((float) Math.sin(this.t * 1.05f)) * 28.0f) + 240.0f + (18.0f * pow))
                        * SUN_BLOOM_SIZE;
        canvas.scale(sin4, sin4);
        color(-1, Math.min(1.0f, 1.65f * f) * sin3 * SUN_GLOW);
        this.paint.setShader(this.sunBloom);
        canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
        canvas.restore();
        int round = Math.round((0.14f * f4) + 9.0f);
        for (int i2 = 0; i2 < round; i2++) {
            float r3 = i2;
            float sin6 = (11.13f * i2) + 7.5f + (((float) Math.sin((this.t * 0.8f) + r3)) * 2.5f);
            float sin7 =
                    (((float) Math.sin((this.t * ((0.037f * r3) + 1.1f)) + (2.1f * r3))) * 0.32f)
                            + 0.57f
                            + (0.32f * pow);
            int i4 = i2 % 4;
            float rnd2 =
                    (i4 == 0 ? 300.0f : (rnd(i2, 6) * 170.0f) + 85.0f)
                            * ((((float) Math.sin((this.t * 0.95f) + r3)) * 0.15f)
                                    + 1.0f
                                    + (pow * 0.12f));
            float f5 = i4 != 0 ? (rnd(i2, 7) * 3.5f) + 1.1f : 2.0f;
            canvas.save();
            canvas.translate(sin, sin2);
            canvas.rotate(sin6);
            canvas.scale(rnd2, 3.6f * f5);
            float f7 = f * sin3 * sin7;
            color(-1, 0.08f * f7);
            this.paint.setShader(this.rayGlow);
            canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
            canvas.scale(1.0f, 0.27f);
            color(-1, f7 * 0.18f);
            canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
            canvas.restore();
        }
        if (this.sunTexture != null) {
            float sin8 =
                    (((float) Math.sin(this.t * 1.05f)) * 22.0f)
                            + 205.0f
                            + (((float) Math.sin(this.t * 1.75f)) * 12.0f)
                            + (14.0f * pow);
            canvas.save();
            canvas.translate(sin, sin2);
            canvas.rotate(
                    (((float) Math.sin(this.t * 0.8f)) * 1.8f)
                            + (((float) Math.sin(this.t * 2.1f)) * 0.5f));
            float height = this.sunTexture.getHeight() / (float) this.sunTexture.getWidth();
            float f12 = -sin8;
            this.spriteTarget.set(f12, f12 * height, sin8, height * sin8);
            this.spritePaint.setColorFilter(this.sourceVisibility);
            this.spritePaint.setAlpha(
                    Math.round(
                            Math.min(1.0f, Math.min(1.0f, 1.7f * f) * sin3) * SUN_GLOW * 255.0f));
            canvas.drawBitmap(this.sunTexture, (Rect) null, this.spriteTarget, this.spritePaint);
            canvas.restore();
        }
        canvas.save();
        canvas.translate(sin, sin2);
        float f8 = ((7.0f * pow) + 51.0f) * 0.8f;
        canvas.scale(f8, f8);
        color(-1, Math.min(1.0f, 2.2f * f) * sin3 * SUN_CORE);
        this.paint.setShader(this.sunCore);
        canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
        canvas.restore();
        canvas.save();
        canvas.translate(sin, sin2);
        float f9 = (4.0f * pow) + 12.0f;
        canvas.scale(f9, f9);
        color(-1, Math.min(1.0f, 2.6f * f) * sin3);
        this.paint.setShader(this.sunCore);
        canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
        canvas.restore();
        canvas.save();
        canvas.translate(sin - 27.0f, sin2 + 38.0f);
        float sin5 = (((float) Math.sin(this.t * 0.85f)) * 24.0f) + 154.0f + (12.0f * pow);
        canvas.scale(sin5, sin5);
        color(-1, ((((float) Math.sin(this.t * 1.15f)) * 0.22f) + 0.62f + (0.25f * pow)) * f);
        this.paint.setShader(this.lensHalo);
        canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
        canvas.restore();
        int round2 = Math.round((f4 * 0.07f) + 5.0f);
        for (int i3 = 0; i3 < round2; i3++) {
            float r9 = i3;
            float sin9 =
                    ((1.064f / (round2 - 1)) * i3)
                            + 0.13f
                            + (((float) Math.sin((this.t * 0.65f) + (r9 * 0.8f))) * 0.02f);
            float sin10 =
                    ((((((float) Math.sin(this.t * 0.33f)) * 26.0f) + this.sceneWidth * 0.5f) - sin)
                                    * sin9
                                    * 2.0f)
                            + sin;
            float sin11 =
                    ((((this.sceneHeight * 0.49f) + (((float) Math.sin(this.t * 0.29f)) * 22.0f))
                                            - sin2)
                                    * sin9
                                    * 2.0f)
                            + sin2;
            float rnd;
            if (i3 % 4 == 0) {
                rnd = 38.0f;
            } else {
                rnd = i3 % 3 == 0 ? 27.0f : (rnd(i3, 17) * 17.0f) + 7.0f;
            }
            float sin12 =
                    rnd * ((((float) Math.sin((this.t * 0.9f) + r9)) * 0.2f) + 1.0f + (0.1f * pow));
            canvas.save();
            canvas.translate(sin10, sin11);
            canvas.scale(sin12, sin12);
            float f14 = f * sin3;
            color(
                    -1,
                    ((((float) Math.sin((this.t * 1.25f) + (r9 * 1.7f))) * 0.34f)
                                    + 0.56f
                                    + (pow * 0.28f))
                            * f14);
            int i6 = i3 % 3;
            this.paint.setShader(this.lensGhosts[i6]);
            if (i6 == 1) {
                canvas.drawPath(this.hexGhost, this.paint);
            } else {
                canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
            }
            if (i3 == 3 || i3 == 6) {
                color(-1, f14 * ((pow * 0.35f) + 0.35f));
                this.paint.setShader(this.lensHalo);
                canvas.scale(1.45f, 1.45f);
                canvas.drawCircle(0.0f, 0.0f, 1.0f, this.paint);
            }
            canvas.restore();
        }
        this.flares.draw(
                canvas,
                this.paint,
                sin,
                sin2,
                this.sceneWidth * 0.5f,
                this.sceneHeight * 0.49f,
                this.t,
                f * sin3);
        this.paint.setShader(null);
        this.paint.setStyle(Paint.Style.FILL);
    }

    private final LensFlares flares = new LensFlares();

    private void ribbonVertex(
            float[] fArr, float[] fArr2, float[] fArr3, float f, float f2, boolean z) {
        int length = fArr.length - 1;
        int min = Math.min(length, (int) f);
        int min2 = Math.min(length, min + 1);
        float f3 = f - min;
        float f4 = fArr[min] + ((fArr[min2] - fArr[min]) * f3);
        float f5 = fArr2[min] + ((fArr2[min2] - fArr2[min]) * f3);
        int max = Math.max(0, min - 1);
        int min3 = Math.min(length, min2);
        float f6 = fArr[min3] - fArr[max];
        float f7 = fArr2[min3] - fArr2[max];
        float hypot = (float) Math.hypot(f6, f7);
        if (hypot < 0.001f) {
            f7 = 1.0f;
            f6 = 0.0f;
            hypot = 1.0f;
        }
        float taper =
                fArr3 == null
                        ? LightningGeometry.taper(f / length)
                        : fArr3[min] + ((fArr3[min2] - fArr3[min]) * f3);
        float f8 = f4 - (((f7 / hypot) * f2) * taper);
        float f9 = f5 + ((f6 / hypot) * f2 * taper);
        Path path = this.bolt;
        if (z) {
            path.moveTo(f8, f9);
        } else {
            path.lineTo(f8, f9);
        }
    }

    private void ribbonLayer(
            Canvas canvas,
            float[] fArr,
            float[] fArr2,
            float[] fArr3,
            int i,
            float f,
            float f2,
            int i2,
            float f3) {
        float f4 = i;
        if (f <= f4) {
            return;
        }
        float min = Math.min(fArr.length - 1, f);
        int i3 = (int) min;
        float f5 = f2 * 0.5f;
        this.bolt.reset();
        ribbonVertex(fArr, fArr2, fArr3, f4, f5, true);
        for (int i4 = i + 1; i4 <= i3; i4++) {
            ribbonVertex(fArr, fArr2, fArr3, i4, f5, false);
        }
        if (min > i3) {
            ribbonVertex(fArr, fArr2, fArr3, min, f5, false);
        }
        float f6 = -f5;
        ribbonVertex(fArr, fArr2, fArr3, min, f6, false);
        while (i3 >= i) {
            ribbonVertex(fArr, fArr2, fArr3, i3, f6, false);
            i3--;
        }
        this.bolt.close();
        color(i2, f3);
        canvas.drawPath(this.bolt, this.paint);
    }

    private void ribbonBolt(
            Canvas canvas,
            float[] fArr,
            float[] fArr2,
            float[] fArr3,
            int i,
            float f,
            float f2,
            float f3,
            float f4,
            float f5) {
        ribbonLayer(canvas, fArr, fArr2, fArr3, i, f, f3 * 1.9f, -7365656, f2 * 0.035f);
        ribbonLayer(canvas, fArr, fArr2, fArr3, i, f, f3, -4801030, f2 * 0.085f);
        ribbonLayer(canvas, fArr, fArr2, fArr3, i, f, f4, -2105345, f2 * 0.38f);
        ribbonLayer(canvas, fArr, fArr2, fArr3, i, f, f5, -1551, Math.min(1.0f, 1.65f * f2));
    }
}
