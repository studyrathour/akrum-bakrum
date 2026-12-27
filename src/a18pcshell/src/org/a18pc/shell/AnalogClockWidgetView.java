package org.a18pc.shell;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.util.Calendar;

/**
 * Exact scalloped Material 3 analog clock widget from Golden Gate Android 18:
 *   r(a) = 95 + 3.6 * cos(12 * a)
 *   day number at x=58, y=5
 *   seconds dot at r=78
 *   minutes hand V-64 (stroke 12 round)
 *   hours hand V-40 (stroke 17 round)
 */
public final class AnalogClockWidgetView extends View {
    private PcTheme theme;
    private final Path facePath = new Path();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean faceBuilt = false;

    public AnalogClockWidgetView(Context ctx, PcTheme theme) {
        super(ctx);
        this.theme = theme;
    }

    public void setTheme(PcTheme theme) {
        this.theme = theme;
        invalidate();
    }

    private void buildFace() {
        facePath.reset();
        for (int i = 0; i < 720; i++) {
            double a = i * Math.PI / 360.0;
            double r = 95.0 + 3.6 * Math.cos(a * 12.0);
            float x = (float) (r * Math.sin(a));
            float y = (float) (-r * Math.cos(a));
            if (i == 0) facePath.moveTo(x, y);
            else facePath.lineTo(x, y);
        }
        facePath.close();
        faceBuilt = true;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float s = Math.min(getWidth(), getHeight());
        if (s <= 0) return;
        if (!faceBuilt) buildFace();

        Calendar cal = Calendar.getInstance();
        int sec = cal.get(Calendar.SECOND);
        int min = cal.get(Calendar.MINUTE);
        int hr = cal.get(Calendar.HOUR);
        int dom = cal.get(Calendar.DAY_OF_MONTH);

        c.save();
        c.translate(getWidth() / 2f, getHeight() / 2f);
        float scale = s / 200f;
        c.scale(scale, scale);

        // Scalloped face
        p.setStyle(Paint.Style.FILL);
        p.setColor(theme.clockFace);
        c.drawPath(facePath, p);

        // Day number
        p.setColor(theme.clockHour);
        p.setTextSize(17f);
        p.setTypeface(PcTheme.font(getContext(), 600));
        p.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(String.valueOf(dom), 58f, -(fm.ascent + fm.descent) / 2f, p);

        // Seconds dot
        double sa = Math.toRadians(sec * 6.0);
        p.setColor(theme.clockDot);
        c.drawCircle((float) (78.0 * Math.sin(sa)), (float) (-78.0 * Math.cos(sa)), 6.6f, p);

        // Minutes hand
        c.save();
        c.rotate(min * 6f + sec * 0.1f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(12f);
        p.setColor(theme.clockMinute);
        c.drawLine(0f, 0f, 0f, -64f, p);
        c.restore();

        // Hours hand
        c.save();
        c.rotate(hr * 30f + min * 0.5f);
        p.setStrokeWidth(17f);
        p.setColor(theme.clockHour);
        c.drawLine(0f, 0f, 0f, -40f, p);
        c.restore();

        c.restore();
    }

    /** Crisp sun + cloud gradient icon matching the At-a-Glance weather badge. */
    public static final class WeatherBadgeView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path cloud = new Path();
        private final RectF rf = new RectF();

        public WeatherBadgeView(Context ctx) {
            super(ctx);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float sx = w / 42f, sy = h / 34f;
            float u = Math.min(sx, sy);

            c.save();
            c.translate((w - 42f * u) / 2f, (h - 34f * u) / 2f);

            p.setShader(new LinearGradient(2 * u, 2 * u, 10 * u, 26 * u,
                    new int[]{0xFFFF9C12, 0xFFFFE334}, new float[]{0f, 0.72f}, Shader.TileMode.CLAMP));
            c.drawCircle(14 * u, 14 * u, 12 * u, p);

            p.setShader(new LinearGradient(14 * u, 10 * u, 16 * u, 32 * u,
                    0xFFFFFFFF, 0xFFBFDCFF, Shader.TileMode.CLAMP));
            cloud.reset();
            rf.set(6 * u, 17 * u, 21 * u, 32 * u);
            cloud.addRoundRect(rf, 7.5f * u, 7.5f * u, Path.Direction.CW);
            c.drawCircle(23 * u, 19 * u, 10.5f * u, p);
            rf.set(10 * u, 18 * u, 39 * u, 32 * u);
            cloud.addRoundRect(rf, 7f * u, 7f * u, Path.Direction.CW);
            c.drawPath(cloud, p);
            p.setShader(null);
            c.restore();
        }
    }
}
