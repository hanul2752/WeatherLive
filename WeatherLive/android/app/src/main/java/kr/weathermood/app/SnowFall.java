package kr.weathermood.app;

/**
 * Snowflakes moved by gravity and the wind (the looks of a flake are not decided here).
 *
 * <p>The physics of a falling flake: it is so light for its size that drag balances its
 * weight almost at once, so it sinks at a steady terminal speed through the air around it
 * and is carried sideways with that air. Every flake sinks at nearly the same real speed;
 * near ones only look faster because they are near. A flake is lopsided, so as it slowly
 * turns, the air pushes it a little to one side, and that side turns with it: it comes
 * down in a loose spiral, not a straight line.
 *
 * <p>The air itself is a light breeze from the left that swells and dies away, with wide,
 * slow eddies in it. The eddies neither squeeze nor stretch the air, so the flakes never
 * gather in clumps or leave holes.
 *
 * <p>Units: the scene is 400 units wide on a phone (y down), time is in seconds.
 */
final class SnowFall {
    static final int MAX = 256;

    // ---- Settings to tune ----
    /** Sinking speed at middle distance, units a second. */
    private static final float SINK = 64.0f;

    /** The breeze: its steady part, and how much it swells and dies away. */
    private static final float BREEZE = 14.0f;

    private static final float GUST = 10.0f;

    /** Speed of the air in the eddies. */
    private static final float EDDY = 7.0f;

    /** Sideways push of a lopsided flake: least, and how much more some get. */
    private static final float SPIRAL = 6.0f;

    private static final float SPIRAL_MORE = 6.0f;

    /** How long a flake takes to follow a change in the air, seconds. */
    private static final float LAG = 0.35f;

    private static final float MARGIN = 28.0f;
    private static final float LONGEST_STEP = 0.1f;
    private static final float TWO_PI = 6.2831855f;

    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];

    /** Where the lopsided side points now, radians. */
    private final float[] side = new float[MAX];

    private final float[] angle = new float[MAX];
    private final float[] born = new float[MAX];
    private final int[] generation = new int[MAX];

    private int count = -1;
    private float width = -1.0f;
    private float height = -1.0f;
    private float lastT = Float.NaN;
    private final float[] air = new float[2];

    /** Moves every flake on to time t; sets them up on first use or when the scene changes. */
    void advance(float t, int n, float sceneWidth, float sceneHeight, float[][] seeds) {
        n = Math.min(MAX, n);
        if (n != this.count
                || sceneWidth != this.width
                || sceneHeight != this.height
                || Float.isNaN(this.lastT)
                || t < this.lastT) {
            setUp(t, n, sceneWidth, sceneHeight, seeds);
            return;
        }
        float dt = Math.min(LONGEST_STEP, t - this.lastT);
        this.lastT = t;
        if (dt <= 0.0f) {
            return;
        }
        for (int i = 0; i < n; i++) {
            fall(i, t, dt, seeds[i]);
            keepInView(i, t);
        }
    }

    /** Where flake i is and how it is turned, and its size (as it always was). */
    void place(int i, float[] seed, ParticleMotion.Sample sample) {
        sample.depth = seed[7];
        sample.perspective = GroundPerspective.scale(sample.depth);
        sample.generation = this.generation[i];
        sample.born = this.born[i];
        sample.landed = false;
        sample.x = this.x[i];
        sample.y = this.y[i];
        sample.angle = this.angle[i];
        sample.scaleX = 1.0f;
        sample.scaleY = 1.0f;
        sample.size =
                (seed[28] * 8.0f + 6.0f)
                        * (random(i, this.generation[i], 0) * 0.16f + 0.88f)
                        * sample.perspective;
        sample.fade = 1.0f;
    }

    private void setUp(float t, int n, float sceneWidth, float sceneHeight, float[][] seeds) {
        this.count = n;
        this.width = sceneWidth;
        this.height = sceneHeight;
        this.lastT = t;
        for (int i = 0; i < n; i++) {
            // Spread evenly over the screen (a low-discrepancy layout), so it is never bare.
            this.x[i] = fraction(0.5f + i * 0.7548777f) * (sceneWidth + 2.0f * MARGIN) - MARGIN;
            this.y[i] = fraction(0.5f + i * 0.5698403f) * (sceneHeight + 2.0f * MARGIN) - MARGIN;
            this.side[i] = TWO_PI * seeds[i][3];
            this.angle[i] = 360.0f * seeds[i][4];
            this.vx[i] = BREEZE * nearness(seeds[i][7]);
            this.vy[i] = sink(seeds[i]);
            this.born[i] = t;
            this.generation[i] = 0;
        }
    }

    private void fall(int i, float t, float dt, float[] seed) {
        float near = nearness(seed[7]);
        // The air where the flake really is: a far flake's place on the screen stands for a wider
        // space.
        wind(this.x[i] / near, this.y[i] / near, t);

        // It turns at its own pace, one way or the other, now a little faster, now slower.
        float way = seed[5] < 0.5f ? -1.0f : 1.0f;
        float turning =
                way
                        * (0.9f + 1.1f * seed[6])
                        * (1.0f + 0.4f * (float) Math.sin(0.43f * t + TWO_PI * seed[8]));
        this.side[i] += turning * dt;
        this.angle[i] += way * (8.0f + 14.0f * seed[9]) * dt;
        float push = (SPIRAL + SPIRAL_MORE * seed[10]) * near;

        // Drag draws its speed towards the air's speed plus its own sinking.
        float aimX = this.air[0] * near + push * (float) Math.cos(this.side[i]);
        float aimY = sink(seed) + this.air[1] * near + 0.4f * push * (float) Math.sin(this.side[i]);
        float follow = 1.0f - (float) Math.exp(-dt / LAG);
        this.vx[i] += (aimX - this.vx[i]) * follow;
        this.vy[i] += (aimY - this.vy[i]) * follow;
        this.x[i] += this.vx[i] * dt;
        this.y[i] += this.vy[i] * dt;
    }

    /** The breeze and its eddies at a place, into {@link #air}. */
    private void wind(float px, float py, float t) {
        // A swell in the breeze crosses the screen from left to right.
        float passing = t - px / 160.0f;
        float swell =
                0.6f * (float) Math.sin(0.52f * passing)
                        + 0.4f * (float) Math.sin(0.31f * passing + 1.7f);
        // Two crossing sets of eddies; each pushes only along its own waves, so the air is never
        // squeezed.
        float a = (float) Math.sin(0.011f * px + 0.007f * py - 0.35f * t);
        float b = (float) Math.sin(0.006f * px - 0.014f * py + 0.27f * t + 2.1f);
        this.air[0] = BREEZE + GUST * swell + EDDY * (-0.54f * a + 0.92f * b);
        this.air[1] = EDDY * (0.84f * a + 0.39f * b);
    }

    /** Off the bottom: a new flake at the top. Off a side: a new one comes in from the other side. */
    private void keepInView(int i, float t) {
        float span = this.width + 2.0f * MARGIN;
        if (this.y[i] > this.height + MARGIN) {
            this.generation[i]++;
            this.born[i] = t;
            this.y[i] = -MARGIN;
            this.x[i] = random(i, this.generation[i], 1) * span - MARGIN;
        } else if (this.x[i] > this.width + MARGIN) {
            this.born[i] = t;
            this.x[i] -= span;
        } else if (this.x[i] < -MARGIN) {
            this.born[i] = t;
            this.x[i] += span;
        }
    }

    /** Steady sinking speed on the screen: all nearly alike (±12%), but near ones look faster. */
    private static float sink(float[] seed) {
        return SINK * (0.88f + 0.24f * seed[26]) * nearness(seed[7]);
    }

    /** How large movement looks at this depth: 0.6 far away to 1.4 near. */
    private static float nearness(float depth) {
        return 0.6f + 1.1f * Math.min(0.72f, GroundPerspective.projected(depth));
    }

    private static float random(int i, int generation, int use) {
        int v = i * 92821 + generation * 68917 + use * 31337 + 701;
        v = (v ^ (v >>> 16)) * 0x45d9f3b;
        v = (v ^ (v >>> 16)) * 0x45d9f3b;
        return ((v ^ (v >>> 16)) >>> 8) / 1.6777216E7f;
    }

    private static float fraction(float v) {
        return v - (float) Math.floor(v);
    }
}
