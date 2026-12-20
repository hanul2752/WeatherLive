package kr.weathermood.app;

/**
 * Petals and leaves moved by gravity and the wind, not by a formula.
 *
 * <p>Each one is a thin plate falling through air (the quasi-steady model of a
 * falling card, after Andersen, Pesavento and Wang 2005): drag is low edge-first
 * and high broadside, lift comes from gliding and from turning, and the air's
 * pressure turns a plate broadside to its motion. From that alone come the real
 * ways a leaf falls: it rocks and glides from side to side, or, if it is heavier
 * or the air pushes it hard, it turns over and over the same way and sails off.
 * The plate moves through moving air (a breeze that wanders, and now and then a
 * gust that sweeps across), so light petals are carried along and heavy leaves
 * lag behind.
 *
 * <p>Two such plates per leaf: one in the picture plane gives its position and
 * how it tilts; one across it (in depth) gives how it turns towards us and away
 * (its foreshortening) and a little nearer and farther (its size).
 *
 * <p>Units: the plate equations work in half-chords and a time unit tau; the
 * scene is 400 units wide (y down) and time is in seconds.
 */
final class LeafFlight {
    static final int MAX = 256;
    private static final float DRAG_A = 1.4f;
    private static final float DRAG_B = 1.0f;
    private static final float LIFT_T = 1.2f;
    private static final float LIFT_R = (float) Math.PI;
    private static final float ADDED_MASS = 0.785f;
    /**
     * Plate time unit for a half-chord of 18 scene units, in seconds (like setting
     * gravity): chosen so nearly all fall down the screen in 5 to 10 s, very few
     * taking more than 12 s.
     */
    private static final float TAU0_LEAVES = 0.30f;
    private static final float TAU0_PETALS = 0.19f;
    private static final float STEP = 0.02f;
    private static final float DEPTH_BETA = 0.7f;

    // Picture plane: position in scene units, velocity and turning in plate units.
    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] u = new float[MAX];
    private final float[] v = new float[MAX];
    private final float[] th = new float[MAX];
    private final float[] w = new float[MAX];
    // Depth plane.
    private final float[] zx = new float[MAX];
    private final float[] zu = new float[MAX];
    private final float[] zv = new float[MAX];
    private final float[] zth = new float[MAX];
    private final float[] zw = new float[MAX];
    private final float[] zMean = new float[MAX];
    // Each leaf's make.
    private final float[] beta = new float[MAX];
    private final float[] mu = new float[MAX];
    private final float[] half = new float[MAX];
    private final float[] tau = new float[MAX];
    private final float[] rest = new float[MAX];
    private final float[] baseSize = new float[MAX];
    private final int[] generation = new int[MAX];
    /** How much of the wind each leaf catches (its shape and how it hangs): a little more or less. */
    private final float[] catchWind = new float[MAX];

    private int count = -1;
    private boolean leaves;
    private float width = -1.0f;
    private float height = -1.0f;
    private float lastT = Float.NaN;
    private float sizeScale = 1.0f;
    private int spawned;
    /** Where and when the last one came in (for coming in in groups). */
    private float groupX;
    private float groupY;
    private float groupT = Float.NEGATIVE_INFINITY;
    private static final float GROUP_WINDOW = 2.5f;
    private final float[] air = new float[3];

    /** Moves everything on to time t (seconds of effect time); sets it up on first use or when the scene changes. */
    void advance(float t, int n, float sceneWidth, float sceneHeight, boolean isLeaves, float scale, float[][] seeds) {
        n = Math.min(MAX, n);
        if (scale != this.sizeScale) {
            this.sizeScale = scale;
            this.count = -1;
        }
        if (n != this.count || isLeaves != this.leaves || sceneWidth != this.width
                || sceneHeight != this.height || Float.isNaN(this.lastT) || t < this.lastT) {
            setUp(t, n, sceneWidth, sceneHeight, isLeaves, seeds);
            return;
        }
        float dt = Math.min(0.1f, t - this.lastT);
        this.lastT = t;
        if (dt <= 0.0f) {
            return;
        }
        for (int i = 0; i < n; i++) {
            fly(i, t, dt);
            keepInView(i, t, seeds);
        }
    }

    private void setUp(float t, int n, float sceneWidth, float sceneHeight, boolean isLeaves, float[][] seeds) {
        this.count = n;
        this.leaves = isLeaves;
        this.width = sceneWidth;
        this.height = sceneHeight;
        this.lastT = t;
        this.spawned = 0;
        for (int i = 0; i < n; i++) {
            float[] s = seeds[i & 255];
            // Petals are light and rock gently; leaves are heavier, rock wider and
            // now and then turn over and over.
            this.beta[i] = isLeaves ? 0.55f + 0.6f * s[2] : 0.6f + 0.6f * s[2];
            this.mu[i] = isLeaves ? 0.5f + 0.03f * s[4] : 0.13f;
            this.baseSize[i] = (isLeaves ? s[28] * 18.0f + 32.0f : s[28] * 12.0f + 18.0f) * this.sizeScale;
            // Drawn half as large again; the leaf fills about 80% of its picture.
            this.half[i] = this.baseSize[i] * 1.5f * 0.4f;
            this.tau[i] = (isLeaves ? TAU0_LEAVES : TAU0_PETALS) * (float) Math.sqrt(this.half[i] / 18.0f);
            this.rest[i] = (s[3] - 0.5f) * 50.0f;
            this.generation[i] = 0;
            // Leaves: some fly a little faster, some a little slower (about ±12%).
            this.catchWind[i] = isLeaves ? 0.88f + 0.24f * s[7] : 1.0f;
            // Spread evenly over the screen (a low-discrepancy layout), so it is never bare.
            this.x[i] = frac(0.5f + i * 0.7548777f) * (sceneWidth + 2.0f * margin(i)) - margin(i);
            this.y[i] = frac(0.5f + i * 0.5698403f) * (sceneHeight + 2.0f * margin(i)) - margin(i);
            launch(i, s);
        }
        // Let them find their way of falling before anyone sees them.
        for (int k = 0; k < 60; k++) {
            float tt = t - 3.0f + k * 0.05f;
            for (int i = 0; i < n; i++) {
                float keepY = this.y[i];
                float keepX = this.x[i];
                fly(i, tt, 0.05f);
                this.x[i] = keepX;
                this.y[i] = keepY;
            }
        }
    }

    /** A fresh start: still, nearly level, a little tilted. */
    private void launch(int i, float[] s) {
        this.u[i] = 0.0f;
        this.v[i] = -0.3f;
        this.th[i] = (s[5] - 0.5f) * 0.8f + 0.3f * (frac(this.spawned * 0.618034f) - 0.5f);
        this.w[i] = 0.0f;
        this.zx[i] = 0.0f;
        this.zMean[i] = 0.0f;
        this.zu[i] = 0.0f;
        this.zv[i] = -0.3f;
        this.zth[i] = (s[6] - 0.5f) * 0.8f;
        this.zw[i] = 0.0f;
    }

    private void fly(int i, float t, float dt) {
        float a = this.half[i];
        float tu = this.tau[i];
        int steps = Math.max(1, (int) Math.ceil(dt / tu / STEP));
        float h = dt / tu / steps;
        float toPlate = tu / a;
        for (int k = 0; k < steps; k++) {
            float tk = t - dt + (k + 1) * (dt / steps);
            wind(this.x[i], this.y[i], tk);
            // Picture plane: plate y is up, the scene's y is down.
            float wx = this.air[0] * toPlate * this.catchWind[i];
            float wy = -this.air[1] * toPlate * this.catchWind[i];
            // Its weight and make never change: how it moves comes from the air alone.
            float[] r = plate(this.u[i], this.v[i], this.th[i], this.w[i], wx, wy, this.beta[i], this.mu[i], h);
            this.u[i] = r[0];
            this.v[i] = r[1];
            this.th[i] = r[2];
            this.w[i] = r[3];
            this.x[i] += this.u[i] * h * a;
            this.y[i] -= this.v[i] * h * a;
            // Depth plane: only how it turns and how near it comes matter.
            float wz = this.air[2] * toPlate;
            // Lighter in depth: it rocks towards us and away, and only now and then turns right over.
            r = plate(this.zu[i], this.zv[i], this.zth[i], this.zw[i], wz, wy, this.beta[i] * DEPTH_BETA, this.mu[i], h);
            this.zu[i] = r[0];
            this.zv[i] = r[1];
            this.zth[i] = r[2];
            this.zw[i] = r[3];
            this.zx[i] += this.zu[i] * h;
        }
        // Size follows how much nearer or farther it is than where it has been lately.
        this.zMean[i] += (this.zx[i] - this.zMean[i]) * Math.min(1.0f, dt / 6.0f);
    }

    private final float[] out = new float[4];

    /** One step of a falling plate in plate units: returns u, v, angle, turning. */
    private float[] plate(float pu, float pv, float angle, float turning, float wx, float wy, float m, float damping, float h) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float ax = pu - wx;
        float ay = pv - wy;
        float vt = ax * c + ay * s;
        float vn = -ax * s + ay * c;
        float speed = (float) Math.sqrt(ax * ax + ay * ay) + 1.0e-6f;
        float drag = (DRAG_A - DRAG_B * (vt * vt - vn * vn) / (speed * speed)) / (float) Math.PI;
        float fx = -drag * speed * ax;
        float fy = -drag * speed * ay;
        float circulation = -LIFT_T * vt * vn / speed + LIFT_R * turning * 0.5f;
        fx += -circulation * ay;
        fy += circulation * ax - m;
        float ft = fx * c + fy * s;
        float fn = -fx * s + fy * c;
        float bt = pu * c + pv * s;
        float bn = -pu * s + pv * c;
        float inertia = m / 3.0f + 0.125f;
        bt += (ft + (m + ADDED_MASS) * turning * bn) / m * h;
        bn += (fn - m * turning * bt) / (m + ADDED_MASS) * h;
        turning += (-ADDED_MASS * vt * vn - (damping + damping * speed) * turning) / inertia * h;
        // Never let a bad moment run away.
        turning = Math.max(-6.0f, Math.min(6.0f, turning));
        angle += turning * h;
        c = (float) Math.cos(angle);
        s = (float) Math.sin(angle);
        this.out[0] = bt * c - bn * s;
        this.out[1] = bt * s + bn * c;
        this.out[2] = angle;
        this.out[3] = turning;
        return this.out;
    }

    /**
     * The air at a point, scene units per second (x right, y down, z towards us).
     * Wind blows one way, as it does: from about 10 o'clock towards 4 o'clock
     * (down and to the right), its heading wandering a little either side. It
     * rises and falls, and two trains of gusts sweep across it from upwind,
     * reaching each place a moment later.
     */
    private void wind(float px, float py, float t) {
        // How strong the wind is here and now: it rises and falls slowly (about
        // every 30 to 60 s), from 0.8 to 1.2 times its usual strength. Since the
        // air pushes a leaf with the square of their speed difference, a stronger
        // wind makes it rock and turn faster and carries it farther.
        float lag = (px * WIND_COS + py * WIND_SIN) / 140.0f;
        double a = 0.5d + 0.5d * Math.sin(0.13d * (t - lag) + 0.8d);
        double b = 0.5d + 0.5d * Math.sin(0.071d * (t - lag) + 2.3d);
        float strength = (float) (0.8d + 0.4d * (0.6d * a * a + 0.4d * b));
        float g1 = gust(t - lag, 23.0f, 4.0f);
        float g2 = gust(t - lag, 37.0f, 17.0f);
        // Small eddies in the flow, quicker and stronger when the wind is up.
        float eddy = strength * strength;
        float along = strength * (WIND_BASE + 4.0f * (float) Math.sin(0.29f * t + py * 0.005f))
                + strength * (32.0f * g1 + 20.0f * g2)
                + eddy * 5.0f * (float) Math.sin(3.1f * t + px * 0.031f + py * 0.017f);
        // The heading wanders slowly, about 10 degrees either side.
        float veer = 0.17f * (float) Math.sin(0.11f * t + 1.3f) + 0.06f * (float) Math.sin(0.53f * t + px * 0.004f);
        float c = WIND_COS - WIND_SIN * veer;
        float sn = WIND_SIN + WIND_COS * veer;
        // Turbulence across the flow: zero on average and about a quarter as strong
        // as the wind itself (as in air near the ground), so the air sways a leaf
        // a little but never holds it up.
        float across = along * TURB_UP * (0.55f * (float) Math.sin(0.45f * t + px * 0.011f)
                + 0.45f * (float) Math.sin(2.3f * t - py * 0.021f + 2.0f));
        if (this.leaves) {
            // Leaves: a steadier, stronger stream from 10 o'clock carries them across
            // on the diagonal, instead of swaying them from side to side.
            along *= LEAF_WIND;
            across *= LEAF_ACROSS;
        }
        this.air[0] = along * c - across * sn;
        this.air[1] = along * sn + across * c;
        // 흩날림: slow whirls of air drift across the screen with the wind. Petals and
        // leaves caught in one are swept round it, then let go and carried on.
        // Petals only: leaves ride the plain, uneven wind (whirls on them looked staged).
        for (int k = 0; !this.leaves && k < WHIRLS; k++) {
            float period = 16.0f + 5.0f * k;
            float phase = frac((t + 7.0f * k) / period);
            float cx = (-0.2f + 1.4f * phase) * this.width + 70.0f * (float) Math.sin(0.4f * t + 2.0f * k);
            float cy = (0.15f + 0.3f * k + 0.5f * phase) * this.height * 0.8f;
            float dx = px - cx;
            float dy = py - cy;
            float r2 = dx * dx + dy * dy;
            float core = WHIRL_CORE * WHIRL_CORE;
            // Turning speed: zero at the middle, strongest at the core radius, fading beyond.
            float swirl = WHIRL_SPEED * (k % 2 == 0 ? 1.0f : -1.0f) * 2.0f * WHIRL_CORE / (r2 / WHIRL_CORE + core / WHIRL_CORE)
                    * (float) Math.sin(Math.PI * phase);
            this.air[0] += -dy * swirl / WHIRL_CORE;
            this.air[1] += dx * swirl / WHIRL_CORE;
            this.air[2] += 0.5f * swirl * (float) Math.sin(1.7f * t + k);
        }
        this.air[2] = along * TURB_SIDE * (0.65f * (float) Math.sin(0.37f * t + px * 0.007f + py * 0.004f)
                + 0.35f * (float) Math.sin(2.7f * t + py * 0.019f + 1.0f));
    }

    /** The wind's mean heading: 30 degrees below level, towards the right (from 10 o'clock). */
    private static final float WIND_COS = (float) Math.cos(Math.toRadians(30.0d));
    private static final float WIND_SIN = (float) Math.sin(Math.toRadians(30.0d));
    private static final float WIND_BASE = 90.0f;
    private static final float TURB_UP = 0.25f;
    private static final float TURB_SIDE = 0.3f;
    private static final int WHIRLS = 3;
    private static final float LEAF_WIND = 1.0f;
    private static final float LEAF_ACROSS = 0.3f;
    private static final float WHIRL_CORE = 130.0f;
    private static final float WHIRL_SPEED = 70.0f;


    /** 0 most of the time, rising smoothly to 1 once every period. */
    private static float gust(float t, float period, float offset) {
        double p = Math.sin(Math.PI * (t + offset) / period);
        return (float) Math.pow(p * p, 4.0d);
    }

    /**
     * Off the bottom or the downwind side (or blown far back): a new leaf comes in
     * from upwind, over the top or the left edge, where the others are fewest, so
     * the screen is evenly filled and never bare in places.
     */
    private void keepInView(int i, float t, float[][] seeds) {
        float m = margin(i);
        if (this.y[i] > this.height + m || this.x[i] > this.width + m
                || this.x[i] < -m - 5.0f || this.y[i] < -m - 170.0f) {
            this.spawned++;
            this.generation[i]++;
            enterUpwind(i);
            // 무리 지어: most come in close behind the one before, so they ride the
            // wind together in a loose stream, as scattering petals do in animation.
            if (!this.leaves && t - this.groupT < GROUP_WINDOW && Math.floorMod(this.spawned, 4) != 0) {
                double hs = Math.sin(this.spawned * 12.9898d) * 43758.5453d;
                float jit = (float) (hs - Math.floor(hs)) - 0.5f;
                this.x[i] = this.groupX + jit * 60.0f;
                this.y[i] = this.groupY - Math.abs(jit) * 50.0f - 15.0f;
            }
            this.groupX = this.x[i];
            this.groupY = this.y[i];
            this.groupT = t;
            launch(i, seeds[i & 255]);
            // It has come from upwind, so it is already falling and drifting the way
            // the air takes it: let it find that before it comes into view.
            float keepX = this.x[i];
            float keepY = this.y[i];
            for (int k = 0; k < 40; k++) {
                fly(i, t - 2.0f + k * 0.05f, 0.05f);
                this.x[i] = keepX;
                this.y[i] = keepY;
            }
        }
    }

    /** Just off screen for leaf i: a little more than half its drawn size, turned any way. */
    private float margin(int i) {
        return this.baseSize[i] * 1.1f;
    }
    /** The way they drift on the whole (from straight down, towards the right), in radians. */
    private static final float DRIFT = 0.55f;
    /** How fast they come down the screen on the whole, scene units per second. */
    private static final float TYPICAL_SPEED = 100.0f;

    /**
     * Picks, from a few places along the upwind edges, the one farthest from every
     * other leaf. Places are spread evenly across the way the leaves drift, so
     * each strip of the screen gets its share.
     */
    private void enterUpwind(int i) {
        float c = (float) Math.cos(DRIFT);
        float sn = (float) Math.sin(DRIFT);
        float m = margin(i);
        float uMin = -m * c - (this.height + m) * sn;
        float uMax = (this.width + m) * c + m * sn;
        float bestX = 0.0f;
        float bestY = -m;
        float best = -1.0f;
        for (int k = 0; k < 16; k++) {
            float u = uMin + frac(this.spawned * 0.618034f + k * 0.7548777f + i * 0.3247f) * (uMax - uMin);
            float ex = (u - m * sn) / c;
            float ey = -m;
            if (ex < -m) {
                ex = -m;
                ey = (-m * c - u) / sn;
            }
            // Judged over the next few seconds, against where the others will be by
            // then (each carried on as it is going now), so it fills a gap that stays.
            float near = Float.MAX_VALUE;
            for (int q = 1; q <= 3; q++) {
                float ahead = q * 1.5f;
                float sx = ex + sn * TYPICAL_SPEED * ahead;
                float sy = ey + c * TYPICAL_SPEED * ahead;
                for (int j = 0; j < this.count; j++) {
                    if (j == i) {
                        continue;
                    }
                    float sj = this.half[j] / this.tau[j] * ahead;
                    float dx = this.x[j] + this.u[j] * sj - sx;
                    float dy = this.y[j] - this.v[j] * sj - sy;
                    near = Math.min(near, dx * dx + dy * dy);
                }
            }
            if (near > best) {
                best = near;
                bestX = ex;
                bestY = ey;
            }
        }
        this.x[i] = bestX;
        this.y[i] = bestY;
    }

    /** Where leaf i is now, for drawing. */
    void place(int i, ParticleMotion.Sample sample) {
        sample.x = this.x[i];
        sample.y = this.y[i];
        // The plate's y is up, the scene's is down, so its turn reads mirrored.
        sample.angle = this.rest[i] - (float) Math.toDegrees(this.th[i]);
        sample.generation = this.generation[i];
        double hsh = Math.sin(this.generation[i] * 12.9898d + i * 78.233d) * 43758.5453d;
        float hash = (float) (hsh - Math.floor(hsh));
        float near = Math.max(-0.15f, Math.min(0.15f, (this.zx[i] - this.zMean[i]) / 8.0f));
        sample.size = this.baseSize[i] * (0.88f + 0.16f * hash) * (1.0f + near);
        sample.fade = 1.0f;
        sample.scaleX = 1.0f;
        sample.scaleY = (float) Math.cos(this.zth[i]);
        sample.landed = false;
        sample.born = Float.NEGATIVE_INFINITY;
    }

    /** How far leaf i has turned towards or away from us (radians, depth plane). */
    float turn(int i) {
        return this.zth[i];
    }

    private static float frac(float f) {
        return f - (float) Math.floor(f);
    }
}
