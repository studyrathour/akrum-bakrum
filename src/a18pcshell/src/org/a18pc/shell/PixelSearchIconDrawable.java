package org.a18pc.shell;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Exact Pixel-Search.svg vector mark for Custom Mode Search button:
 * viewBox="15.5 15.5 19 19"
 *   search ring (23.75, 23.75, r=5.05, strokeWidth=3.25) + handle (27.45,27.45 -> 31.35,31.35)
 */
public final class PixelSearchIconDrawable extends Drawable {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PixelSearchIconDrawable() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height());
        if (s <= 0) return;
        float u = s / 19f;
        float ox = b.left + (b.width() - s) / 2f;
        float oy = b.top + (b.height() - s) / 2f;

        c.save();
        c.translate(ox - 15.5f * u, oy - 15.5f * u);

        stroke.setShader(new LinearGradient(
                19f * u, 18f * u, 32.5f * u, 32.5f * u,
                new int[]{0xFF4185FF, 0xFF285EDB, 0xFF193DAE},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        stroke.setStrokeWidth(3.25f * u);
        c.drawCircle(23.75f * u, 23.75f * u, 5.05f * u, stroke);
        c.drawLine(27.45f * u, 27.45f * u, 31.35f * u, 31.35f * u, stroke);
        stroke.setShader(null);

        c.restore();
    }

    @Override public void setAlpha(int alpha) { stroke.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
