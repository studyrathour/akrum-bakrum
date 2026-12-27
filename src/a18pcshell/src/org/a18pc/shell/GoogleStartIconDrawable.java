package org.a18pc.shell;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * Exact 4-dot Google-colored Start / Desktop menu mark from Golden Gate Android 18:
 * viewBox="0 0 36 36"
 *   blue  (10,10,r=6.2,#4285ff)
 *   red   (25,10,r=6.2,#f34a42)
 *   yellow(10,25,r=6.2,#fbbc04)
 *   green ring (23.6,23.6,r=5.2,stroke=#16aa63,width=3.6) + handle m27.7 27.7 4.7 4.7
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

        fill.setColor(0xFF4285FF);
        c.drawCircle(10f * u, 10f * u, 6.2f * u, fill);

        fill.setColor(0xFFF34A42);
        c.drawCircle(25f * u, 10f * u, 6.2f * u, fill);

        fill.setColor(0xFFFBBC04);
        c.drawCircle(10f * u, 25f * u, 6.2f * u, fill);

        stroke.setColor(0xFF16AA63);
        stroke.setStrokeWidth(3.6f * u);
        c.drawCircle(23.6f * u, 23.6f * u, 5.2f * u, stroke);
        c.drawLine(27.7f * u, 27.7f * u, 32.4f * u, 32.4f * u, stroke);

        c.restore();
    }

    @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); stroke.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); stroke.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
