package kr.weathermood.app;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Realistic shaded weather icons (sun, cloud, rain, snow, thunder) for the widgets and the
 * forecast screens. Drawn on a 32-unit grid with gradients only (no blur filters), so it looks
 * the same in widget bitmaps and hardware-accelerated views.
 */
public final class WeatherIcon extends Drawable {
    private static final int[] WHITE = {0xFFFFFFFF, 0xFFE6EBF0, 0xFFA9B4C0};
    private static final int[] GREY = {0xFFE9EDF1, 0xFFB9C2CC, 0xFF7D8894};
    private static final int[] DARK = {0xFFB4BCC6, 0xFF7A8490, 0xFF454D57};

    /** Cloud puffs: x, y, radius. */
    private static final float[][] PUFFS = {
        {8.5f, 19.5f, 4f}, {24.5f, 19f, 4.3f}, {12.5f, 14.5f, 4.8f}, {20.5f, 12.8f, 5.3f},
        {16f, 15.5f, 6f}, {11.5f, 19f, 4.6f}, {20.5f, 18.5f, 5f}, {15.5f, 20.5f, 4.2f}
    };

    private final String name;
    private final int size;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Path cloud;

    public WeatherIcon(String name, int size) {
        this.name = name == null ? "sun" : name;
        this.size = size;
    }

    @Override
    public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 32f, getBounds().height() / 32f);
        switch (name) {
            case "cloud":
                cloud(c, 0f, 1.05f, WHITE);
                break;
            case "rain":
                cloud(c, -3.5f, 0.95f, GREY);
                drop(c, 11f, 25f);
                drop(c, 17f, 27.5f);
                drop(c, 23f, 25f);
                break;
            case "snow":
            case "frost":
                cloud(c, -3.5f, 0.95f, WHITE);
                flake(c, 11f, 25.5f);
                flake(c, 17f, 28.3f);
                flake(c, 23f, 25.5f);
                break;
            case "thunder":
                cloud(c, -3.5f, 0.95f, DARK);
                bolt(c);
                break;
            default:
                sun(c);
                break;
        }
        c.restore();
    }

    private void fill(Shader s) {
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.FILL);
        p.setShader(s);
    }

    private void sun(Canvas c) {
        fill(
                new RadialGradient(
                        16f,
                        16f,
                        15.5f,
                        new int[] {0x66FFC23A, 0x33FFB02E, 0x00FFA726},
                        new float[] {0.45f, 0.7f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawCircle(16f, 16f, 15.5f, p);
        fill(
                new RadialGradient(
                        16f,
                        16f,
                        15.5f,
                        new int[] {0x88FFD54F, 0x00FFC107},
                        new float[] {0.5f, 1f},
                        Shader.TileMode.CLAMP));
        for (int i = 0; i < 12; i++) {
            c.save();
            c.rotate(i * 30f, 16f, 16f);
            path.reset();
            path.moveTo(15.1f, 7f);
            path.lineTo(16f, 0.8f);
            path.lineTo(16.9f, 7f);
            path.close();
            c.drawPath(path, p);
            c.restore();
        }
        fill(
                new RadialGradient(
                        13.2f,
                        12.7f,
                        11.2f,
                        new int[] {0xFFFFF6C4, 0xFFFFCB3D, 0xFFF59A1B},
                        new float[] {0f, 0.55f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawCircle(16f, 16f, 9f, p);
    }

    /** A cumulus built from overlapping puffs: lit from above, shaded under each puff, soft shadow below. */
    private void cloud(Canvas c, float dy, float k, int[] tone) {
        c.save();
        c.translate(16f, 18f + dy);
        c.scale(k, k);
        c.translate(-16f, -18f);
        fill(new RadialGradient(16f, 24.5f, 12.5f, 0x50000000, 0x00000000, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, 0.22f, 16f, 24.5f);
        c.drawCircle(16f, 24.5f, 12.5f, p);
        c.restore();
        if (cloud == null) {
            cloud = new Path();
            for (float[] u : PUFFS) {
                Path one = new Path();
                one.addCircle(u[0], u[1], u[2], Path.Direction.CW);
                cloud.op(one, Path.Op.UNION);
            }
        }
        fill(
                new LinearGradient(
                        0f,
                        7f,
                        0f,
                        24.5f,
                        tone,
                        new float[] {0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawPath(cloud, p);
        c.save();
        c.clipPath(cloud);
        for (float[] u : PUFFS) {
            float y = u[1] + u[2] * 0.9f, r = u[2] * 1.1f;
            fill(new RadialGradient(u[0], y, r, 0x30000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawCircle(u[0], y, r, p);
        }
        for (float[] u : PUFFS) {
            float x = u[0] - u[2] * 0.25f, y = u[1] - u[2] * 0.35f, r = u[2] * 0.95f;
            fill(new RadialGradient(x, y, r, 0x99FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, p);
        }
        c.restore();
        c.restore();
    }

    private void drop(Canvas c, float x, float y) {
        c.save();
        c.translate(x, y);
        c.rotate(12f);
        path.reset();
        path.moveTo(0f, -4.2f);
        path.cubicTo(0.5f, -2.4f, 1.9f, -0.8f, 1.9f, 0.7f);
        path.cubicTo(1.9f, 2.1f, 1.05f, 2.7f, 0f, 2.7f);
        path.cubicTo(-1.05f, 2.7f, -1.9f, 2.1f, -1.9f, 0.7f);
        path.cubicTo(-1.9f, -0.8f, -0.5f, -2.4f, 0f, -4.2f);
        path.close();
        fill(
                new RadialGradient(
                        0.6f,
                        1.2f,
                        3.4f,
                        new int[] {0xE0BFE8FF, 0xD058A8F0, 0xE01C5FBF},
                        new float[] {0f, 0.6f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        fill(null);
        p.setColor(0xEEFFFFFF);
        c.drawOval(-1.2f, -0.6f, -0.4f, 1.3f, p);
        fill(new RadialGradient(0f, 2.2f, 1.6f, 0x88FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(0f, 2f, 1.4f, p);
        c.restore();
    }

    private void flake(Canvas c, float x, float y) {
        fill(new RadialGradient(x, y, 3.4f, 0x66CFE8FF, 0x00CFE8FF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, 3.4f, p);
        fill(null);
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.6f);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 3; i++) {
            c.save();
            c.rotate(i * 60f + 15f, x, y);
            for (int sg = -1; sg <= 1; sg += 2) {
                c.drawLine(x, y, x, y + sg * 2.5f, p);
                c.drawLine(x, y + sg * 1.5f, x - 0.75f, y + sg * 2.2f, p);
                c.drawLine(x, y + sg * 1.5f, x + 0.75f, y + sg * 2.2f, p);
            }
            c.restore();
        }
        fill(null);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 0.6f, p);
    }

    private void bolt(Canvas c) {
        fill(
                new RadialGradient(
                        16.5f,
                        25f,
                        9f,
                        new int[] {0x88FFE27A, 0x22FFC107, 0x00FFC107},
                        new float[] {0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawCircle(16.5f, 25f, 9f, p);
        path.reset();
        path.moveTo(18.5f, 19f);
        path.lineTo(12.5f, 26f);
        path.lineTo(16.2f, 26f);
        path.lineTo(14f, 31.5f);
        path.lineTo(21f, 23.5f);
        path.lineTo(17.3f, 23.5f);
        path.lineTo(19.8f, 19f);
        path.close();
        fill(
                new LinearGradient(
                        14f,
                        19f,
                        18f,
                        31f,
                        new int[] {0xFFFFFDE8, 0xFFFFE066, 0xFFFFA000},
                        new float[] {0f, 0.4f, 1f},
                        Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        fill(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.35f);
        p.setColor(0xAAFFFFFF);
        c.drawPath(path, p);
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public int getOpacity() {
        return -3;
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter cf) {}
}
