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
 * Coloured, shaded weather icons (sun, cloud, rain, snow, thunder) for the widgets and the
 * forecast screens. Drawn on a 32-unit grid with gradients only, so it looks the same in
 * software (widget bitmaps) and hardware-accelerated views.
 */
public final class WeatherIcon extends Drawable {
    private final String name;
    private final int size;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();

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
                cloud(c, 0f, 1f, 0xFFFFFFFF, 0xFFC3CDD8);
                break;
            case "rain":
                cloud(c, -3.5f, 0.92f, 0xFFEEF2F6, 0xFF97A3B1);
                drop(c, 11f, 24.5f);
                drop(c, 17f, 26.5f);
                drop(c, 23f, 24.5f);
                break;
            case "snow":
            case "frost":
                cloud(c, -3.5f, 0.92f, 0xFFFFFFFF, 0xFFB4C0CD);
                flake(c, 11f, 25f);
                flake(c, 17f, 28f);
                flake(c, 23f, 25f);
                break;
            case "thunder":
                cloud(c, -3.5f, 0.92f, 0xFFC9D0D8, 0xFF5F6975);
                bolt(c);
                break;
            default:
                sun(c);
                break;
        }
        c.restore();
    }

    private void reset(Shader s) {
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.FILL);
        p.setShader(s);
    }

    private void sun(Canvas c) {
        reset(new RadialGradient(16f, 16f, 15f, new int[]{0x66FFC23A, 0x33FFB02E, 0x00FFA726},
                new float[]{0.45f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(16f, 16f, 15f, p);
        reset(new RadialGradient(13.5f, 13f, 10f, new int[]{0xFFFFF6C4, 0xFFFFCB3D, 0xFFF59A1B},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(16f, 16f, 8f, p);
    }

    /** A soft cumulus: puffs merged into one shape, lit from above, with a faint shadow below. */
    private void cloud(Canvas c, float dy, float k, int light, int dark) {
        c.save();
        c.translate(16f, 18f + dy);
        c.scale(k, k);
        c.translate(-16f, -18f);
        reset(new RadialGradient(16f, 24.5f, 12f, 0x33000000, 0x00000000, Shader.TileMode.CLAMP));
        c.save();
        c.scale(1f, 0.25f, 16f, 24.5f);
        c.drawCircle(16f, 24.5f, 12f, p);
        c.restore();
        path.reset();
        path.addCircle(10.5f, 17.5f, 5.5f, Path.Direction.CW);
        path.addCircle(16.5f, 13.5f, 7.5f, Path.Direction.CW);
        path.addCircle(23f, 17f, 5.5f, Path.Direction.CW);
        path.addRoundRect(5f, 16f, 28.5f, 23f, 3.5f, 3.5f, Path.Direction.CW);
        reset(new LinearGradient(0f, 6f, 0f, 23f, new int[]{light, light, dark},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        reset(new RadialGradient(14f, 10f, 9f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        c.restore();
    }

    private void drop(Canvas c, float x, float y) {
        path.reset();
        path.moveTo(x, y - 3.6f);
        path.cubicTo(x + 0.6f, y - 2f, x + 2f, y - 0.6f, x + 2f, y + 0.6f);
        path.cubicTo(x + 2f, y + 2f, x + 1.1f, y + 2.6f, x, y + 2.6f);
        path.cubicTo(x - 1.1f, y + 2.6f, x - 2f, y + 2f, x - 2f, y + 0.6f);
        path.cubicTo(x - 2f, y - 0.6f, x - 0.6f, y - 2f, x, y - 3.6f);
        path.close();
        reset(new LinearGradient(x - 2f, y - 3f, x + 2f, y + 3f, 0xFF9FDCFF, 0xFF2E7BE6, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        reset(null);
        p.setColor(0xCCFFFFFF);
        c.drawCircle(x - 0.8f, y + 0.4f, 0.55f, p);
    }

    private void flake(Canvas c, float x, float y) {
        reset(new RadialGradient(x - 0.6f, y - 0.6f, 2.4f, 0xFFFFFFFF, 0xFFD5E6F7, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, 2.1f, p);
        reset(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.35f);
        p.setColor(0x6687A6C4);
        c.drawCircle(x, y, 2.1f, p);
    }

    private void bolt(Canvas c) {
        path.reset();
        path.moveTo(18.5f, 19f);
        path.lineTo(12.5f, 26f);
        path.lineTo(16.2f, 26f);
        path.lineTo(14f, 31.5f);
        path.lineTo(21f, 23.5f);
        path.lineTo(17.3f, 23.5f);
        path.lineTo(19.8f, 19f);
        path.close();
        reset(new LinearGradient(14f, 19f, 18f, 31f, 0xFFFFF0A0, 0xFFFFA914, Shader.TileMode.CLAMP));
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
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
    }
}
