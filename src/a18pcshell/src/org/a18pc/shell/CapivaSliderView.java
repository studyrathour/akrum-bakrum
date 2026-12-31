package org.a18pc.shell;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Exact Golden Gate / Android 18 split-track slider:
 * - Track height 30dp, left active bar rounded (11dp / 2dp), right low bar (2dp / 11dp)
 * - Vertical accent thumb 3dp x 38dp
 * - Trailing icon inside right track segment (18dp)
 */
public final class CapivaSliderView extends View {
    public interface Listener {
        void onChanged(float fraction, boolean fromUser);
    }

    private float value = 0.72f;
    private int activeColor = 0xFF90BEFF;
    private int trackColor = 0xFF061B3B;
    private int iconColor = 0xFFE3EBFF;
    private int onAccentColor = 0xFF002E60;
    private PcIconDrawable endIcon;
    private Listener listener;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final android.graphics.Path path = new android.graphics.Path();
    private boolean compact = false;

    public CapivaSliderView(Context ctx) {
        super(ctx);
        setClickable(true);
        setFocusable(true);
    }

    public void setCompact(boolean compact) {
        if (this.compact != compact) {
            this.compact = compact;
            requestLayout();
            invalidate();
        }
    }

    public void setStyle(int activeColor, int trackColor, int iconColor, int iconType) {
        setStyle(activeColor, trackColor, iconColor, 0xFF002E60, iconType);
    }

    public void setStyle(int activeColor, int trackColor, int iconColor, int onAccentColor, int iconType) {
        this.activeColor = activeColor;
        this.trackColor = trackColor;
        this.iconColor = iconColor;
        this.onAccentColor = onAccentColor;
        this.endIcon = new PcIconDrawable(iconType, iconColor);
        invalidate();
    }

    public void setValue(float fraction) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        if (Math.abs(clamped - this.value) > 0.001f) {
            this.value = clamped;
            invalidate();
        }
    }

    public float getValue() {
        return value;
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = PcTheme.dp(getContext(), compact ? 32 : 40);
        int w = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float trackH = PcTheme.dp(getContext(), compact ? 26 : 32);
        float ty = (h - trackH) / 2f;
        float tb = ty + trackH;
        float thumbW = PcTheme.dp(getContext(), 3);
        float gap = PcTheme.dp(getContext(), 4);
        float outerR = PcTheme.dp(getContext(), compact ? 13 : 16);
        float innerR = PcTheme.dp(getContext(), 2);

        float usable = Math.max(1f, w - thumbW - 2 * gap);
        float thumbCenter = gap + thumbW / 2f + value * usable;
        float leftEnd = Math.max(0f, thumbCenter - thumbW / 2f - gap);
        float rightStart = Math.min(w, thumbCenter + thumbW / 2f + gap);

        // Left active segment (16dp left pill, 2dp right near thumb)
        if (leftEnd > PcTheme.dp(getContext(), 3)) {
            paint.setColor(activeColor);
            rf.set(0, ty, leftEnd, tb);
            float lr = Math.min(outerR, leftEnd / 2f);
            float rr = Math.min(innerR, leftEnd / 2f);
            path.reset();
            path.addRoundRect(rf, new float[]{lr, lr, rr, rr, rr, rr, lr, lr}, android.graphics.Path.Direction.CW);
            c.drawPath(path, paint);
        }

        // Right inactive segment (2dp left near thumb, 16dp right pill)
        float rightW = w - rightStart;
        if (rightW > PcTheme.dp(getContext(), 3)) {
            paint.setColor(trackColor);
            rf.set(rightStart, ty, w, tb);
            float lr = Math.min(innerR, rightW / 2f);
            float rr = Math.min(outerR, rightW / 2f);
            path.reset();
            path.addRoundRect(rf, new float[]{lr, lr, rr, rr, rr, rr, lr, lr}, android.graphics.Path.Direction.CW);
            c.drawPath(path, paint);
        }

        // Vertical thumb divider (3dp x 40dp)
        paint.setColor(activeColor);
        rf.set(thumbCenter - thumbW / 2f, 0, thumbCenter + thumbW / 2f, h);
        c.drawRoundRect(rf, thumbW, thumbW, paint);

        // Trailing icon inside right track
        if (endIcon != null) {
            int iconSize = PcTheme.dp(getContext(), compact ? 15 : 18);
            int rightMargin = PcTheme.dp(getContext(), compact ? 9 : 10);
            int ix = Math.round(w - rightMargin - iconSize);
            int iy = Math.round((h - iconSize) / 2f);
            endIcon.setColor(ix < thumbCenter ? onAccentColor : iconColor);
            endIcon.setBounds(ix, iy, ix + iconSize, iy + iconSize);
            endIcon.draw(c);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_UP) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float f = Math.max(0f, Math.min(1f, e.getX() / Math.max(1f, getWidth())));
            if (Math.abs(value - f) > 0.001f) {
                setValue(f);
                if (listener != null) listener.onChanged(value, true);
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        if (e.getAction() == MotionEvent.ACTION_SCROLL) {
            float v = e.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (Math.abs(v) > 0.01f) {
                value = Math.max(0f, Math.min(1f, value + (v > 0 ? 0.05f : -0.05f)));
                invalidate();
                if (listener != null) listener.onChanged(value, true);
                return true;
            }
        }
        return super.onGenericMotionEvent(e);
    }
}
