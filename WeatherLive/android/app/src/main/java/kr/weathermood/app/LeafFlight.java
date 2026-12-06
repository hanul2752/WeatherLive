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
     * gravity): chosen so a leaf or petal takes about 15 to 20 s to cross the screen.
     */
    private static final float TAU0_LEAVES = 0.26f;
    private static final float TAU0_PETALS = 0.21f;
    private static final float STEP = 0.02f;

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
    // Each leaf's own slow rhythm: how it catches the air changes as it goes.
    private final float[] moodRate = new float[MAX];
    private final float[] moodPhase = new float[MAX];
    private final float[] tau = new float[MAX];
    private final float[] rest = new float[MAX];
    private final float[] baseSize = new float[MAX];
    private final int[] generation = new int[MAX];

    private int count = -1;
    private boolean leaves;
    private float width = -1.0f;
    private float height = -1.0f;
    private float lastT = Float.NaN;
    private float sizeScale = 1.0f;
    private int spawned;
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
            keepInView(i, seeds);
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
            this.beta[i] = isLeaves ? 0.55f + 0.3f * s[2] : 0.48f + 0.14f * s[2];
            this.mu[i] = isLeaves ? 0.12f + 0.03f * s[4] : 0.13f;
            this.baseSize[i] = (isLeaves ? s[28] * 18.0f + 32.0f : s[28] * 12.0f + 18.0f) * this.sizeScale;
            // Drawn half as large again; the leaf fills about 80% of its picture.
            this.half[i] = this.baseSize[i] * 1.5f * 0.4f;
            this.tau[i] = (isLeaves ? TAU0_LEAVES : TAU0_PETALS) * (float) Math.sqrt(this.half[i] / 18.0f);
            this.rest[i] = (s[3] - 0.5f) * 50.0f;
            this.moodRate[i] = 0.7f + 0.6f * s[7];
            this.moodPhase[i] = s[8] * 6.2831855f;
            this.generation[i] = 0;
            // Spread evenly over the screen (a low-discrepancy layout), so it is never bare.
            this.x[i] = frac(0.5f + i * 0.7548777f) * (sceneWidth + 160.0f) - 80.0f;
            this.y[i] = frac(0.5f + i * 0.5698403f) * (sceneHeight + 160.0f) - 80.0f;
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
        mix(i, t);
        for (int k = 0; k < steps; k++) {
            float tk = t - dt + (k + 1) * (dt / steps);
            wind(this.x[i], this.y[i], tk);
            // Picture plane: plate y is up, the scene's y is down.
            float wx = this.air[0] * toPlate;
            float wy = -this.air[1] * toPlate;
            // 휭: a puff that carries the leaf off, as strong as the wind is now.
            float[] r = plate(this.u[i], this.v[i], this.th[i], this.w[i], wx + this.whoosh * this.strength * toPlate, wy, this.mixBeta, this.mixMu, h);
            this.u[i] = r[0];
            this.v[i] = r[1];
            this.th[i] = r[2];
            this.w[i] = r[3];
            this.x[i] += this.u[i] * h * a;
            this.y[i] -= this.v[i] * h * a;
            // Depth plane: only how it turns and how near it comes matter.
            float wz = this.air[2] * toPlate;
            // Lighter in depth: it rocks towards us and away, and only now and then turns right over.
            r = plate(this.zu[i], this.zv[i], this.zth[i], this.zw[i], wz, wy, this.mixDepthBeta, this.mixMu, h);
            this.zu[i] = r[0];
            this.zv[i] = r[1];
            this.zth[i] = r[2];
            this.zw[i] = r[3];
            this.zx[i] += this.zu[i] * h;
        }
        // Size follows how much nearer or farther it is than where it has been lately.
        this.zMean[i] += (this.zx[i] - this.zMean[i]) * Math.min(1.0f, dt / 6.0f);
    }

    /**
     * A leaf goes through three ways of moving, in its own order and time, easing
     * from one to the next: 살랑살랑 (it rocks gently and drifts down), 휭 (the wind
     * catches it and carries it off sideways) and 빙글빙글 (it turns over and over
     * the same way). How heavy it is to the air and how much it resists turning set
     * which way a plate falls, so the three are made by easing those, plus a puff
     * of wind for 휭.
     */
    private void mix(int i, float t) {
        float r = this.moodRate[i];
        float p = this.moodPhase[i];
        // Round the three, about every 70 to 130 s, unevenly: one or two changes in a fall.
        float phase = p + t * 0.065f * r + 0.9f * (float) Math.sin(t * 0.04f * r + p * 1.7f);
        float calm = Math.max(0.0f, (float) Math.cos(phase));
        float whoosh = Math.max(0.0f, (float) Math.cos(phase - 2.0943952f));
        float spin = Math.max(0.0f, (float) Math.cos(phase - 4.1887903f));
        calm = calm * calm * calm;
        whoosh = whoosh * whoosh * whoosh;
        spin = spin * spin * spin;
        // Once it turns over it tends to keep turning, so 빙글빙글 is given a smaller
        // share to end up about a third of the time; leaves turn over less than petals.
        // A little calm is always mixed in, so a smaller share really shortens it.
        calm = calm * (this.leaves ? 1.5f : 1.2f) + 0.06f;
        spin *= this.leaves ? 0.15f : 0.3f;
        float sum = calm + whoosh + spin + 1.0e-6f;
        calm /= sum;
        whoosh /= sum;
        spin /= sum;
        // Weighted in log terms: calm light and well damped, spin heavy and free.
        float lnBeta = calm * LN_CALM_BETA + spin * LN_SPIN_BETA;
        float lnMu = calm * LN_CALM_MU + spin * LN_SPIN_MU;
        this.mixBeta = this.beta[i] * (float) Math.exp(lnBeta);
        // A leaf turns towards us and away but seldom right over (it has no side picture).
        this.mixDepthBeta = this.beta[i] * 0.7f * (float) Math.exp(calm * LN_CALM_BETA + spin * (this.leaves ? 0.0f : 0.8f) * LN_SPIN_BETA);
        this.mixMu = this.mu[i] * (float) Math.exp(lnMu);
        this.whoosh = whoosh * (this.leaves ? 55.0f : 70.0f);
    }

    private static final float LN_CALM_BETA = (float) Math.log(0.45d);
    private static final float LN_CALM_MU = (float) Math.log(3.0d);
    private static final float LN_SPIN_BETA = (float) Math.log(1.75d);
    private static final float LN_SPIN_MU = (float) Math.log(0.45d);
    private float mixBeta;
    private float mixDepthBeta;
    private float mixMu;
    private float whoosh;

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
     * The air at a point, scene units per second (x right, y down, z towards us):
     * a breeze that wanders, and two trains of gusts that sweep across from the
     * left, reaching each place a moment later.
     */
    private void wind(float px, float py, float t) {
        // How strong the wind is here and now: it rises and falls slowly (about
        // every 30 to 60 s) and arrives from the left, from 0.4 to 1.6 times its
        // usual strength. Everything the air does below scales with it, and since
        // the air pushes a leaf with the square of their speed difference, a
        // stronger wind makes it rock and turn faster and carries it farther.
        float lag = px / 140.0f;
        double a = 0.5d + 0.5d * Math.sin(0.13d * (t - lag) + 0.8d);
        double b = 0.5d + 0.5d * Math.sin(0.071d * (t - lag) + 2.3d);
        float strength = (float) (0.4d + 1.2d * (0.6d * a * a + 0.4d * b));
        this.strength = strength;
        float breeze = strength * (15.0f + 4.0f * (float) Math.sin(0.29f * t + py * 0.005f));
        float g1 = gust(t - lag, 23.0f, 4.0f);
        float g2 = gust(t - lag, 37.0f, 17.0f);
        // Small eddies in the flow, quicker and stronger when the wind is up.
        float eddy = strength * strength;
        this.air[0] = breeze + strength * (25.0f * g1 + 16.0f * g2)
                + eddy * 5.0f * (float) Math.sin(3.1f * t + px * 0.031f + py * 0.017f);
        this.air[1] = eddy * (5.0f * (float) Math.sin(0.45f * t + px * 0.011f)
                + 4.0f * (float) Math.sin(2.3f * t - py * 0.021f + 2.0f)) - 6.0f * strength * (g1 + g2);
        this.air[2] = eddy * (6.0f * (float) Math.sin(0.37f * t + px * 0.007f + py * 0.004f)
                + 3.0f * (float) Math.sin(2.7f * t + py * 0.019f + 1.0f));
    }

    /** The wind's strength at the last point asked (0.4 to 1.6). */
    private float strength = 1.0f;

    /** 0 most of the time, rising smoothly to 1 once every period. */
    private static float gust(float t, float period, float offset) {
        double p = Math.sin(Math.PI * (t + offset) / period);
        return (float) Math.pow(p * p, 4.0d);
    }

    /** Off the bottom: a new leaf above the top. Off a side: back in from the other side. */
    private void keepInView(int i, float[][] seeds) {
        if (this.y[i] > this.height + 90.0f) {
            this.spawned++;
            this.generation[i]++;
            this.y[i] = -90.0f;
            this.x[i] = frac(0.5f + this.spawned * 0.7548777f + i * 0.3247f) * (this.width + 160.0f) - 80.0f;
            launch(i, seeds[i & 255]);
        } else if (this.y[i] < -260.0f) {
            // Blown far up and away: it comes back from below the top edge as another leaf.
            this.generation[i]++;
            this.y[i] = -90.0f;
        }
        float span = this.width + 200.0f;
        if (this.x[i] > this.width + 100.0f) {
            this.x[i] -= span;
        } else if (this.x[i] < -100.0f) {
            this.x[i] += span;
        }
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
