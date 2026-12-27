package org.a18pc.shell;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/**
 * Draws the 6 live preview cards matching Golden Gate Android 18 Settings -> Desktop & taskbar:
 *   kind = KIND_MODE:     0=Standard Android, 1=Single Bar, 2=Dock
 *   kind = KIND_LAUNCHER: 0=Start menu, 1=Classic Launchpad, 2=Modern library
 */
public final class BarPreviewView extends View {
    public static final int KIND_MODE = 0;
    public static final int KIND_LAUNCHER = 1;

    private final int kind;
    private final int index;
    private boolean selected;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();
    private final int[] dotColors = {0xFF4285FF, 0xFFF34A42, 0xFFFBBC04, 0xFF16AA63, 0xFFFF8A65, 0xFF90BEFF};

    public BarPreviewView(Context ctx, int mode) {
        this(ctx, KIND_MODE, mode);
    }

    public BarPreviewView(Context ctx, int kind, int index) {
        super(ctx);
        this.kind = kind;
        this.index = index;
    }

    public void setSelectedMode(boolean sel) {
        this.selected = sel;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = Math.round(w * 0.56f);
        if (h < PcTheme.dp(getContext(), 68)) h = PcTheme.dp(getContext(), 68);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        PcTheme theme = PcTheme.of(getContext());
        float w = getWidth();
        float h = getHeight();
        float r = PcTheme.dp(getContext(), 10);

        rf.set(0, 0, w, h);
        c.save();
        path.reset();
        path.addRoundRect(rf, r, r, Path.Direction.CW);
        c.clipPath(path);

        // Real wallpaper backdrop
        Bitmap wall = PcTheme.wallpaper(getContext(), PcConfig.getWallpaperIndex(getContext()));
        if (wall != null) {
            Rect src = new Rect(0, 0, wall.getWidth(), wall.getHeight());
            float wa = (float) wall.getWidth() / wall.getHeight();
            float va = w / Math.max(1f, h);
            if (wa > va) {
                int nw = Math.round(wall.getHeight() * va);
                int ox = (wall.getWidth() - nw) / 2;
                src.set(ox, 0, ox + nw, wall.getHeight());
            } else {
                int nh = Math.round(wall.getWidth() / va);
                int oy = (wall.getHeight() - nh) / 2;
                src.set(0, oy, wall.getWidth(), oy + nh);
            }
            c.drawBitmap(wall, src, rf, p);
        } else {
            p.setColor(theme.bg);
            c.drawRect(rf, p);
        }

        // Bottom bar geometry
        float barH = h * 0.19f;
        p.setStyle(Paint.Style.FILL);
        if (kind == KIND_MODE && index == PcConfig.MODE_DOCK) {
            // Top menu bar
            p.setColor(PcTheme.withAlpha(theme.taskBg, 0xEE));
            c.drawRect(0, 0, w, h * 0.11f, p);
            // Floating bottom dock pill
            float dw = w * 0.64f;
            float dx = (w - dw) / 2f;
            float dy = h - barH - h * 0.06f;
            p.setColor(theme.taskBg);
            c.drawRoundRect(new RectF(dx, dy, dx + dw, dy + barH), barH / 2f, barH / 2f, p);
            drawDots(c, w / 2f, dy + barH / 2f, 6, barH * 0.24f, w * 0.085f);
        } else {
            // Edge-to-edge bottom taskbar
            p.setColor(theme.taskBg);
            c.drawRect(0, h - barH, w, h, p);
            drawDots(c, w / 2f, h - barH / 2f, 5, barH * 0.24f, w * 0.08f);
            if (kind == KIND_MODE && index == PcConfig.MODE_SINGLE_BAR) {
                p.setColor(theme.ink);
                c.drawRoundRect(new RectF(w * 0.81f, h - barH * 0.62f, w * 0.94f, h - barH * 0.38f),
                        barH, barH, p);
            }
        }

        // Launcher overlay sketches
        if (kind == KIND_LAUNCHER) {
            if (index == PcConfig.LAUNCHER_START) {
                float pw = w * 0.38f, ph = h * 0.54f;
                float px = (w - pw) / 2f, py = h - barH - ph - h * 0.05f;
                p.setColor(PcTheme.withAlpha(theme.surface, 0xF5));
                c.drawRoundRect(new RectF(px, py, px + pw, py + ph), r * 0.8f, r * 0.8f, p);
                drawGridDots(c, px + pw * 0.16f, py + ph * 0.22f, pw * 0.68f, ph * 0.56f, 4, 3);
            } else if (index == PcConfig.LAUNCHER_CLASSIC) {
                p.setColor(0x99030E29);
                c.drawRect(0, 0, w, h - barH, p);
                p.setColor(0x66FFFFFF);
                c.drawRoundRect(new RectF(w * 0.22f, h * 0.10f, w * 0.78f, h * 0.15f), 8, 8, p);
                drawGridDots(c, w * 0.12f, h * 0.26f, w * 0.76f, h * 0.38f, 6, 3);
            } else {
                float pw = w * 0.30f, ph = h * 0.64f;
                float px = w * 0.06f, py = h - barH - ph - h * 0.05f;
                p.setColor(PcTheme.withAlpha(theme.surface, 0xF5));
                c.drawRoundRect(new RectF(px, py, px + pw, py + ph), r * 0.8f, r * 0.8f, p);
                drawGridDots(c, px + pw * 0.18f, py + ph * 0.16f, pw * 0.64f, ph * 0.68f, 3, 4);
            }
        }

        c.restore();

        // Checkmark badge top-right when selected
        if (selected) {
            float br = PcTheme.dp(getContext(), 9);
            float cx = w - br - PcTheme.dp(getContext(), 5);
            float cy = br + PcTheme.dp(getContext(), 5);
            p.setStyle(Paint.Style.FILL);
            p.setColor(theme.accent);
            c.drawCircle(cx, cy, br, p);
            PcIconDrawable chk = new PcIconDrawable(PcIconDrawable.CHECK, theme.onAccent);
            int is = Math.round(br * 1.15f);
            chk.setBounds(Math.round(cx - is / 2f), Math.round(cy - is / 2f),
                    Math.round(cx + is / 2f), Math.round(cy + is / 2f));
            chk.draw(c);
        }
    }

    private void drawDots(Canvas c, float cx, float cy, int n, float r, float step) {
        float startX = cx - (n - 1) * step / 2f;
        for (int i = 0; i < n; i++) {
            p.setColor(i == 0 ? 0xFFFFFFFF : dotColors[i % dotColors.length]);
            c.drawCircle(startX + i * step, cy, r, p);
        }
    }

    private void drawGridDots(Canvas c, float x, float y, float w, float h, int cols, int rows) {
        float dx = cols > 1 ? w / (cols - 1) : 0;
        float dy = rows > 1 ? h / (rows - 1) : 0;
        float r = Math.min(w / (cols * 3f), h / (rows * 3f)) + 1.2f;
        int k = 0;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                p.setColor(dotColors[k++ % dotColors.length]);
                c.drawCircle(x + col * dx, y + row * dy, r, p);
            }
        }
    }
}
