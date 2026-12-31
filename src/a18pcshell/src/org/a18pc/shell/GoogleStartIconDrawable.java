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
 * Exact Pixel-Start.svg vector mark for Custom Mode Start menu button:
 * viewBox="0 0 36 36"
 *   cobalt circle (9.6, 9.6, r=6.35)
 *   sky circle    (24.35, 9.6, r=6.35)
 *   iris circle   (9.6, 24.35, r=6.35)
 *   search ring   (23.75, 23.75, r=5.05, strokeWidth=3.25) + handle (27.45,27.45 -> 31.35,31.35)
 */
public final class GoogleStartIconDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    public GoogleStartIconDrawable() {
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height());
        if (s <= 0) return;
        float u = s / 36f;
        float ox = b.left + (b.width() - s) / 2f;
        float oy = b.top + (b.height() - s) / 2f;

        c.save();
        c.translate(ox, oy);

        // Cobalt top-left circle
        fill.setShader(new LinearGradient(
                4.77f * u, 4.27f * u, 13.66f * u, 15.70f * u,
                new int[]{0xFF123CBF, 0xFF2358E4, 0xFF417EFF},
                new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(9.6f * u, 9.6f * u, 6.35f * u, fill);

        // Sky top-right circle
        fill.setShader(new LinearGradient(
                20.29f * u, 3.76f * u, 28.80f * u, 15.95f * u,
                new int[]{0xFFAAD7FF, 0xFF80B4FB, 0xFF4E8CF9},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(24.35f * u, 9.6f * u, 6.35f * u, fill);

        // Iris bottom-left circle
        fill.setShader(new LinearGradient(
                4.52f * u, 18.64f * u, 14.68f * u, 29.94f * u,
                new int[]{0xFF96B0FF, 0xFF7287FA, 0xFF4359EF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(9.6f * u, 24.35f * u, 6.35f * u, fill);
        fill.setShader(null);

        // Search lens + handle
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

    @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); stroke.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); stroke.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
