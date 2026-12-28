package kr.weathermood.app;

import java.util.ArrayList;
import java.util.Random;

/**
 * Raindrops landing on a window. No Android classes, so it can be tested and measured without a
 * phone. Lengths are scene units (a phone is 400 wide, about 6 units per mm).
 *
 * <p>A raindrop hits the glass, spreads into a thin disc, is pulled back into a bead by surface
 * tension, trembles and comes to rest. Beads that touch become one. A bead sticks until it is too
 * heavy for its width; then it runs down, taking up what lies in its path.
 *
 * <p>The pane starts dry. A bead only comes from a landing, and only goes by becoming one with
 * another bead or by running off the bottom: nothing fades in or out.
 */
final class GlassDrops {
    // ---- 1. Principles: sizes, times and forces ----

    /** Seconds a raindrop is seen flying in, spreading, and drawing back. Real ones take about
     *  0.01 and 0.05 s to spread and draw back; slowed down so that the eye can follow. */
    static final float FLY = 0.08f, SPREAD = 0.06f, RECOIL = 0.20f;

    /** Widest disc compared with the bead it leaves. */
    static final float SPREAD_MAX = 1.85f;

    /** Trembling after landing or joining: turns per second, seconds to die down. */
    static final float TREMBLE_HZ = 7f, TREMBLE_FADE = 0.16f;

    /** Seconds two touching beads take to become one. */
    static final float JOIN = 0.18f;

    /** Beads wider than this (radius) are too heavy to stick; each spot of glass differs a little. */
    static final float STICK_MIN = 10.4f, STICK_MAX = 12.4f;

    /** Running: pull, drag time and slowest speed (a running drop never stops half way). */
    static final float PULL = 900f, DRAG = 0.55f, SLOWEST = 110f, FASTEST = 430f;

    static final float RUNNER_MAX = 16f;

    /** Raindrops per second on a 400 x 870 pane at amount 1, and how many of them are big. */
    static final float RATE = 21f, BIG = 0.26f, MIDDLE = 0.48f;

    /** Chance that a raindrop falls close to a bead that is already big. */
    static final float ON_BIG = 0.20f;

    /** Small raindrops spread and draw back faster; the least share of the times above. */
    static final float QUICKEST = 0.45f;

    /** Wind: how far sideways a raindrop flies in, as a share of its fall. */
    static final float SLANT = 0.06f;

    static final float LONGEST_STEP = 1f / 60f;

    static final class Drop {
        float x, y;
        float r; // radius now
        float size; // radius it is heading for
        float stick; // radius at which it lets go
        double born; // time it touches the glass
        double hit = -9; // time of the last landing or joining on it
        float wobble; // strength of that
        boolean splash; // spreads into a disc when it lands
        // Thrown out of another drop's rim: where from. It flies until `born`.
        boolean thrown;
        float outX, outY;
        double thrownAt;
        // Running down: the path is x = px + slope * (y - py) + bends(y).
        boolean runs;
        float v, vTrail, px, py, slope, bend;
        double gone = -1; // time it ran off the bottom
        // Being taken up by another bead.
        Drop into;
        double joinAt;
        float fromX, fromY, fromR;
        Drop partner; // the largest bead joining this one now
        final float[] seed = new float[6];
        Object picture; // kept by whoever draws it while it lies still
    }

    final ArrayList<Drop> drops = new ArrayList<>();
    private final Random random;
    final float width, height;
    private float amount;
    double time;
    int landed, started;
    private float due;

    GlassDrops(float width, float height, long seed) {
        this.width = width;
        this.height = height;
        this.random = new Random(seed);
    }

    // ---- 2. Usual course ----

    /** Moves on by dt seconds, in short steps. amount: how much it rains, 0.15..1. */
    void advance(float dt, float amount) {
        this.amount = amount;
        int n = (int) Math.ceil(dt / LONGEST_STEP - 1e-3f);
        for (int i = 0; i < n; i++) {
            step(dt / n);
        }
        pairUp();
    }

    private void step(float dt) {
        time += dt;
        due += dt * RATE * amount * (width * height) / (400f * 870f);
        while (due > 1f) {
            due -= 1f;
            rain();
        }
        for (int i = 0; i < drops.size(); i++) {
            Drop d = drops.get(i);
            if (d.into != null) {
                pullIn(d);
            } else if (time >= d.born) {
                if (time - dt < d.born) {
                    land(d);
                }
                if (d.into == null) {
                    rest(d, dt);
                }
            }
        }
        for (int i = 0; i < drops.size(); i++) {
            Drop d = drops.get(i);
            if (d.runs && d.gone < 0) {
                run(d, dt);
            }
        }
        handOver();
        drops.removeIf(this::finished);
    }

    private void rain() {
        float kind = random.nextFloat();
        float r =
                kind < BIG
                        ? range(6.8f, 10.8f)
                        : kind < BIG + MIDDLE ? range(2.8f, 5.4f) : range(1.4f, 2.4f);
        Drop d = add(range(0f, width), range(-10f, height), r, time + FLY);
        d.splash = true;
        if (r > 2.5f && random.nextFloat() < ON_BIG) {
            Drop big = biggest();
            if (big != null) {
                d.x = big.x + range(-7f, 7f);
                d.y = big.y - range(0f, 9f);
            }
        }
    }

    private Drop add(float x, float y, float r, double born) {
        Drop d = new Drop();
        d.x = x;
        d.y = y;
        d.r = d.size = r;
        d.born = born;
        d.stick = range(STICK_MIN, STICK_MAX);
        for (int i = 0; i < d.seed.length; i++) {
            d.seed[i] = random.nextFloat();
        }
        drops.add(d);
        return d;
    }

    /** The moment it touches: it joins a bigger bead, or takes up the smaller ones it covers. */
    private void land(Drop d) {
        landed++;
        d.hit = d.born;
        d.wobble = d.splash ? 1f : 0f;
        for (int k = 0; k < drops.size(); k++) {
            Drop o = drops.get(k);
            if (o == d || !lies(o)) {
                continue;
            }
            if (distance(d, o) < (d.splash ? 1.25f * d.r : d.r) + o.r) {
                if (o.size > d.size) {
                    join(d, o);
                    return;
                }
                join(o, d);
            }
        }
        if (d.splash && d.r > 5.5f) {
            // Tiny droplets thrown out of the rim.
            int n = 1 + random.nextInt(3);
            for (int i = 0; i < n; i++) {
                double a = random.nextFloat() * Math.PI * 2;
                float far = d.r * range(2f, 3.3f);
                Drop t =
                        add(
                                d.x + (float) Math.cos(a) * far,
                                d.y + (float) Math.sin(a) * far * 0.9f,
                                range(0.7f, 1.6f),
                                time + range(0.10f, 0.17f));
                t.thrown = true;
                t.thrownAt = time;
                t.outX = d.x + (float) Math.cos(a) * d.r;
                t.outY = d.y + (float) Math.sin(a) * d.r;
            }
        }
    }

    /** Lying on the glass: it settles to its size, and lets go when too heavy. */
    private void rest(Drop d, float dt) {
        boolean swells = d.size - d.r > 0.02f;
        d.r = swells ? d.r + (d.size - d.r) * Math.min(1f, dt * 11f) : d.size;
        if (swells && !d.runs) {
            touchNeighbours(d);
        }
        if (!d.runs
                && d.size > d.stick
                && age(d) > (SPREAD + RECOIL) * pace(d)
                && time - d.hit > 0.12f) {
            d.runs = true;
            started++;
            d.v = 0f;
            d.px = d.x;
            d.py = d.y;
            d.slope = range(-0.045f, 0.045f);
            d.bend = random.nextFloat() * 6.2832f;
        }
    }

    private void run(Drop d, float dt) {
        // Weight grows with r^3, the grip of the glass only with the width.
        float heavy = 1f - (d.stick * d.stick) / (d.r * d.r) * 0.86f;
        d.v += (PULL * Math.max(0.1f, heavy) * 2.2f - d.v / DRAG) * dt;
        // Uneven glass: it goes faster and slower, but keeps going.
        float uneven = 1f + 0.35f * (float) Math.sin(d.y * 0.055f + d.bend * 3f);
        float v = Math.min(FASTEST, Math.max(d.v, Math.min(SLOWEST, (d.y - d.py) * 6f + 14f)));
        v *= uneven;
        d.vTrail += (v - d.vTrail) * Math.min(1f, dt * 5f);
        d.y += v * dt;
        d.x = pathX(d, d.y);
        d.size = Math.max(d.stick * 1.01f, Math.min(RUNNER_MAX, d.size) - 0.5f * dt);
        for (int k = 0; k < drops.size(); k++) {
            Drop o = drops.get(k);
            if (o != d && lies(o) && !o.runs && distance(d, o) < (d.r + o.r) * 0.98f) {
                join(o, d);
            }
        }
        if (d.y > height + 40f) {
            d.gone = time;
        }
    }

    /** A bead that has grown runs into its neighbours: they become one too. */
    private void touchNeighbours(Drop d) {
        for (int k = 0; k < drops.size(); k++) {
            Drop o = drops.get(k);
            if (o != d && lies(o) && !o.runs && distance(d, o) < (d.r + o.r) * 0.95f) {
                if (o.size > d.size) {
                    join(d, o);
                    return;
                }
                join(o, d);
            }
        }
    }

    private void join(Drop small, Drop big) {
        small.into = big;
        small.joinAt = time;
        small.fromX = small.x - big.x;
        small.fromY = small.y - big.y;
        small.fromR = small.r;
        big.size = (float) Math.cbrt(Math.pow(big.size, 3) + Math.pow(small.size, 3));
        float share = small.size / big.size;
        if (!big.runs && share > 0.3f && age(big) > (SPREAD + RECOIL) * pace(big)) {
            big.hit = time;
            big.wobble = Math.min(1f, share * 1.1f);
        }
    }

    private void pullIn(Drop d) {
        float s = Math.min(1f, (float) (time - d.joinAt) / JOIN);
        float k = 1f - s * s * (3f - 2f * s);
        d.x = d.into.x + d.fromX * k;
        d.y = d.into.y + d.fromY * k;
        d.r = Math.max(0.3f, d.fromR * (0.35f + 0.65f * k));
    }

    static float bends(float y, float b) {
        return 2.6f * (float) Math.sin(y * 0.021f + b)
                + 1.2f * (float) Math.sin(y * 0.057f + b * 2.3f)
                + 0.35f * (float) Math.sin(y * 0.21f + b * 4.1f);
    }

    static float pathX(Drop d, float y) {
        return d.px + d.slope * (y - d.py) + bends(y, d.bend) - bends(d.py, d.bend);
    }

    /** Seconds since it touched the glass (negative while flying in). */
    float age(Drop d) {
        return (float) (time - d.born);
    }

    /** Where a droplet thrown out of a rim is on its way, 0..1. */
    float thrownWay(Drop d) {
        return Math.min(1f, (float) ((time - d.thrownAt) / (d.born - d.thrownAt)));
    }

    /** Nothing about it changes: it can be drawn once and kept. */
    boolean still(Drop d) {
        return lies(d)
                && !d.runs
                && d.partner == null
                && d.r == d.size
                && age(d) > (SPREAD + RECOIL) * pace(d)
                && time - d.hit > 1.4;
    }

    /** Finds for each bead the largest one joining it: the two are drawn as one body. */
    private void pairUp() {
        for (int i = 0; i < drops.size(); i++) {
            drops.get(i).partner = null;
        }
        for (int i = 0; i < drops.size(); i++) {
            Drop d = drops.get(i);
            if (d.into != null && (d.into.partner == null || d.r > d.into.partner.r)) {
                d.into.partner = d;
            }
        }
    }

    /** A small raindrop is quicker: its share of the times above. */
    private static float pace(Drop d) {
        return Math.max(QUICKEST, Math.min(1f, d.size / 8f));
    }

    /** Radius as drawn, and how flat (1 = thin disc, 0 = bead). */
    float drawnRadius(Drop d) {
        float t = age(d) / pace(d);
        if (!d.splash || d.into != null || t > SPREAD + RECOIL) {
            return d.r;
        }
        if (t < SPREAD) {
            float s = t / SPREAD;
            return d.r * (0.45f + (SPREAD_MAX - 0.45f) * (float) Math.sqrt(s));
        }
        float s = (t - SPREAD) / RECOIL;
        s = s * s * (3f - 2f * s);
        return d.r * (SPREAD_MAX + (0.93f - SPREAD_MAX) * s);
    }

    float flatness(Drop d) {
        float r = drawnRadius(d) / d.r;
        return d.splash && d.into == null && age(d) < (SPREAD + RECOIL) * pace(d)
                ? Math.max(0f, Math.min(1f, (r - 1.05f) / 0.6f))
                : 0f;
    }

    /** Stretch across (+) or down (-) while it trembles. */
    float tremble(Drop d) {
        float t =
                (float) (time - d.hit)
                        - (d.hit == d.born ? (SPREAD + RECOIL * 0.8f) * pace(d) : 0f);
        if (t < 0f || t > 1f) {
            return 0f;
        }
        return -0.13f
                * d.wobble
                * (float) (Math.sin(t * TREMBLE_HZ * 6.2832) * Math.exp(-t / TREMBLE_FADE));
    }

    // ---- 3. Exceptions ----

    /** On the glass and still a drop of its own. */
    private boolean lies(Drop d) {
        return d.into == null && time >= d.born && d.gone < 0;
    }

    private Drop biggest() {
        // One of the big ones, not always the same.
        Drop best = null;
        float top = 0f;
        for (Drop d : drops) {
            float score = d.size * range(0.8f, 1f);
            if (lies(d)
                    && !d.runs
                    && d.size > 8f
                    && d.y > 0f
                    && d.y < height * 0.75f
                    && score > top) {
                top = score;
                best = d;
            }
        }
        return best;
    }

    private boolean finished(Drop d) {
        if (d.into != null) {
            return time - d.joinAt >= JOIN;
        }
        if (d.gone >= 0) {
            return time - d.gone > 1.5f;
        }
        return false;
    }

    /** The bead it was joining has itself joined another: go along with that one. */
    private void handOver() {
        for (Drop d : drops) {
            if (d.into != null && d.into.into != null) {
                d.into = d.into.into;
                d.joinAt = time;
                d.fromX = d.x - d.into.x;
                d.fromY = d.y - d.into.y;
                d.fromR = d.r;
            }
        }
    }

    private static float distance(Drop a, Drop b) {
        return (float) Math.hypot(a.x - b.x, a.y - b.y);
    }

    private float range(float lo, float hi) {
        return lo + (hi - lo) * random.nextFloat();
    }
}
