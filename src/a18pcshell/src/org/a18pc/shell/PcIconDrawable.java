package org.a18pc.shell;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Lightweight vector icons drawn on Canvas in CapivaOS's unified thin-rounded stroke style.
 */
public final class PcIconDrawable extends Drawable {
    public static final int PENCIL = 1;
    public static final int SETTINGS = 2;
    public static final int POWER = 3;
    public static final int CHEVRON_DOWN = 4;
    public static final int SUN = 5;
    public static final int MUSIC = 6;
    public static final int MORE_VERT = 7;
    public static final int WIFI = 8;
    public static final int BLUETOOTH = 9;
    public static final int CAST = 10;
    public static final int MODES = 11;
    public static final int AIRPLANE = 12;
    public static final int ROTATE = 13;
    public static final int BATTERY_SAVER = 14;
    public static final int CLOCK = 15;
    public static final int HOME_ICON = 16;
    public static final int RECORD = 17;
    public static final int NIGHT_LIGHT = 18;
    public static final int DARK_MODE = 19;
    public static final int CAMERA = 20;
    public static final int KEYBOARD = 21;
    public static final int NOTES = 22;
    public static final int ASSIST = 23;
    public static final int SEARCH = 24;
    public static final int START_APPS = 25;
    public static final int NAV_BACK = 26;
    public static final int NAV_HOME = 27;
    public static final int NAV_RECENTS = 28;
    public static final int BELL = 29;
    public static final int TRASH = 30;
    public static final int HISTORY = 31;
    public static final int LOCK = 32;
    public static final int RESTART = 33;
    public static final int SCREENSHOT = 34;
    public static final int CLOSE = 35;
    public static final int FOLDER = 36;
    public static final int FILE = 37;
    public static final int TROPHY = 38;
    public static final int BATTERY = 39;
    public static final int PREV = 40;
    public static final int PLAY = 41;
    public static final int PAUSE = 42;
    public static final int NEXT = 43;
    public static final int ETHERNET = 44;
    public static final int CHECK = 45;
    public static final int RESIZE = 46;
    public static final int DESKTOP_TOOLS = 47;
    public static final int MONITOR = 48;
    public static final int EDIT_TILES = 49;
    public static final int HOTSPOT = 50;
    public static final int QR = 51;
    public static final int MIC = 52;
    public static final int CALC = 53;
    public static final int SOUND_SLIDERS = 54;
    public static final int CHEVRON_RIGHT = 55;
    public static final int ARROW_BACK = 56;
    public static final int VIEW_CATEGORY = 57;
    public static final int VIEW_GRID = 58;
    public static final int VIEW_LIST = 59;
    public static final int WALLPAPER = 60;
    public static final int CALENDAR = 61;
    public static final int ARROW_UP_RIGHT = 62;

    private final int type;
    private final Paint stroke;
    private final Paint fill;
    private final Path path = new Path();
    private final RectF rf = new RectF();

    public PcIconDrawable(int type, int color) {
        this.type = type;
        this.stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.stroke.setStyle(Paint.Style.STROKE);
        this.stroke.setStrokeCap(Paint.Cap.ROUND);
        this.stroke.setStrokeJoin(Paint.Join.ROUND);
        this.stroke.setColor(color);
        this.fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.fill.setStyle(Paint.Style.FILL);
        this.fill.setColor(color);
    }

    public void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        invalidateSelf();
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        float s = Math.min(b.width(), b.height());
        c.save();
        c.translate(b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f);
        float u = s / 24f;
        stroke.setStrokeWidth(1.9f * u);
        path.reset();

        switch (type) {
            case PENCIL:
                path.moveTo(4 * u, 20 * u);
                path.lineTo(8 * u, 19 * u);
                path.lineTo(19 * u, 8 * u);
                path.lineTo(16 * u, 5 * u);
                path.lineTo(5 * u, 16 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case SETTINGS:
                c.drawCircle(12 * u, 12 * u, 3.2f * u, stroke);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    float x1 = 12 * u + (float) Math.cos(a) * 6.2f * u;
                    float y1 = 12 * u + (float) Math.sin(a) * 6.2f * u;
                    float x2 = 12 * u + (float) Math.cos(a) * 9.0f * u;
                    float y2 = 12 * u + (float) Math.sin(a) * 9.0f * u;
                    c.drawLine(x1, y1, x2, y2, stroke);
                }
                break;
            case POWER:
                rf.set(5 * u, 5 * u, 19 * u, 19 * u);
                c.drawArc(rf, -55, 290, false, stroke);
                c.drawLine(12 * u, 3 * u, 12 * u, 11 * u, stroke);
                break;
            case CHEVRON_DOWN:
                path.moveTo(6.5f * u, 9.5f * u);
                path.lineTo(12 * u, 15 * u);
                path.lineTo(17.5f * u, 9.5f * u);
                c.drawPath(path, stroke);
                break;
            case SUN:
                c.drawCircle(12 * u, 12 * u, 3.8f * u, fill);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    c.drawLine(
                            12 * u + (float) Math.cos(a) * 6.5f * u,
                            12 * u + (float) Math.sin(a) * 6.5f * u,
                            12 * u + (float) Math.cos(a) * 9.2f * u,
                            12 * u + (float) Math.sin(a) * 9.2f * u,
                            stroke);
                }
                break;
            case MUSIC:
                c.drawLine(10 * u, 17 * u, 10 * u, 6 * u, stroke);
                c.drawLine(10 * u, 6 * u, 18 * u, 4.5f * u, stroke);
                c.drawLine(18 * u, 4.5f * u, 18 * u, 15 * u, stroke);
                c.drawCircle(7.8f * u, 17 * u, 2.5f * u, fill);
                c.drawCircle(15.8f * u, 15 * u, 2.5f * u, fill);
                break;
            case MORE_VERT:
                c.drawCircle(12 * u, 6 * u, 1.8f * u, fill);
                c.drawCircle(12 * u, 12 * u, 1.8f * u, fill);
                c.drawCircle(12 * u, 18 * u, 1.8f * u, fill);
                break;
            case WIFI:
                rf.set(2.5f * u, 5 * u, 21.5f * u, 24 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                rf.set(6 * u, 9 * u, 18 * u, 21 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                rf.set(9.2f * u, 12.6f * u, 14.8f * u, 18.2f * u);
                c.drawArc(rf, -135, 90, false, stroke);
                c.drawCircle(12 * u, 18.5f * u, 1.4f * u, fill);
                break;
            case BLUETOOTH:
                path.moveTo(7 * u, 7.5f * u);
                path.lineTo(17 * u, 16.5f * u);
                path.lineTo(12 * u, 21 * u);
                path.lineTo(12 * u, 3 * u);
                path.lineTo(17 * u, 7.5f * u);
                path.lineTo(7 * u, 16.5f * u);
                c.drawPath(path, stroke);
                break;
            case CAST:
                rf.set(3 * u, 5 * u, 21 * u, 18 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                c.drawCircle(5.5f * u, 16.5f * u, 1.2f * u, fill);
                rf.set(2 * u, 13 * u, 9 * u, 20 * u);
                c.drawArc(rf, -90, 90, false, stroke);
                break;
            case MODES:
                c.drawCircle(12 * u, 12 * u, 8.2f * u, fill);
                Paint cut = new Paint(fill);
                cut.setColor(0xFFFFFFFF);
                cut.setStyle(Paint.Style.STROKE);
                cut.setStrokeWidth(2.2f * u);
                c.drawLine(8 * u, 12 * u, 16 * u, 12 * u, cut);
                break;
            case AIRPLANE:
                path.moveTo(12 * u, 3 * u);
                path.lineTo(13.8f * u, 9.5f * u);
                path.lineTo(21 * u, 14 * u);
                path.lineTo(21 * u, 16 * u);
                path.lineTo(13.8f * u, 13.5f * u);
                path.lineTo(13.5f * u, 18.5f * u);
                path.lineTo(16 * u, 20.5f * u);
                path.lineTo(16 * u, 21.8f * u);
                path.lineTo(12 * u, 20.5f * u);
                path.lineTo(8 * u, 21.8f * u);
                path.lineTo(8 * u, 20.5f * u);
                path.lineTo(10.5f * u, 18.5f * u);
                path.lineTo(10.2f * u, 13.5f * u);
                path.lineTo(3 * u, 16 * u);
                path.lineTo(3 * u, 14 * u);
                path.lineTo(10.2f * u, 9.5f * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case ROTATE:
                rf.set(5 * u, 5 * u, 19 * u, 19 * u);
                c.drawArc(rf, -40, 260, false, stroke);
                path.moveTo(18 * u, 4 * u);
                path.lineTo(18.8f * u, 9 * u);
                path.lineTo(14 * u, 8.2f * u);
                c.drawPath(path, stroke);
                break;
            case BATTERY:
            case BATTERY_SAVER:
                rf.set(4 * u, 7 * u, 19 * u, 17 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                rf.set(19.5f * u, 10 * u, 21.2f * u, 14 * u);
                c.drawRoundRect(rf, 0.8f * u, 0.8f * u, fill);
                if (type == BATTERY_SAVER) {
                    c.drawLine(9 * u, 12 * u, 14 * u, 12 * u, stroke);
                    c.drawLine(11.5f * u, 9.5f * u, 11.5f * u, 14.5f * u, stroke);
                } else {
                    rf.set(6.2f * u, 9.2f * u, 15.8f * u, 14.8f * u);
                    c.drawRoundRect(rf, 1 * u, 1 * u, fill);
                }
                break;
            case CLOCK:
                c.drawCircle(12 * u, 12.5f * u, 7.8f * u, stroke);
                c.drawLine(12 * u, 8.5f * u, 12 * u, 12.5f * u, stroke);
                c.drawLine(12 * u, 12.5f * u, 15.2f * u, 14.2f * u, stroke);
                c.drawLine(5 * u, 5.5f * u, 8 * u, 3.5f * u, stroke);
                c.drawLine(19 * u, 5.5f * u, 16 * u, 3.5f * u, stroke);
                break;
            case HOME_ICON:
                path.moveTo(4 * u, 11 * u);
                path.lineTo(12 * u, 4 * u);
                path.lineTo(20 * u, 11 * u);
                path.lineTo(20 * u, 20 * u);
                path.lineTo(14.5f * u, 20 * u);
                path.lineTo(14.5f * u, 14 * u);
                path.lineTo(9.5f * u, 14 * u);
                path.lineTo(9.5f * u, 20 * u);
                path.lineTo(4 * u, 20 * u);
                path.close();
                c.drawPath(path, stroke);
                break;
            case RECORD:
                c.drawCircle(12 * u, 12 * u, 8 * u, stroke);
                c.drawCircle(12 * u, 12 * u, 3.8f * u, fill);
                break;
            case NIGHT_LIGHT:
            case DARK_MODE:
                path.addCircle(12 * u, 12 * u, 7.8f * u, Path.Direction.CW);
                c.drawCircle(12 * u, 12 * u, 7.6f * u, stroke);
                rf.set(6.5f * u, 6.5f * u, 17.5f * u, 17.5f * u);
                c.drawArc(rf, 90, 180, true, fill);
                break;
            case CAMERA:
                rf.set(3.5f * u, 7 * u, 20.5f * u, 19 * u);
                c.drawRoundRect(rf, 2.2f * u, 2.2f * u, stroke);
                c.drawCircle(12 * u, 13 * u, 3.2f * u, stroke);
                c.drawLine(8.5f * u, 7 * u, 10 * u, 4.5f * u, stroke);
                c.drawLine(14 * u, 4.5f * u, 15.5f * u, 7 * u, stroke);
                c.drawLine(10 * u, 4.5f * u, 14 * u, 4.5f * u, stroke);
                break;
            case KEYBOARD:
                rf.set(3 * u, 6 * u, 21 * u, 18 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                for (int r = 0; r < 2; r++) {
                    for (int col = 0; col < 5; col++) {
                        c.drawCircle((6.5f + col * 2.75f) * u, (9.8f + r * 2.8f) * u, 0.9f * u, fill);
                    }
                }
                c.drawLine(8 * u, 15.4f * u, 16 * u, 15.4f * u, stroke);
                break;
            case NOTES:
                rf.set(5 * u, 3.5f * u, 19 * u, 20.5f * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                c.drawLine(8.5f * u, 8.5f * u, 15.5f * u, 8.5f * u, stroke);
                c.drawLine(8.5f * u, 12.2f * u, 15.5f * u, 12.2f * u, stroke);
                c.drawLine(8.5f * u, 15.9f * u, 12.8f * u, 15.9f * u, stroke);
                break;
            case ASSIST:
                path.moveTo(12 * u, 3 * u);
                path.quadTo(13.2f * u, 10.8f * u, 21 * u, 12 * u);
                path.quadTo(13.2f * u, 13.2f * u, 12 * u, 21 * u);
                path.quadTo(10.8f * u, 13.2f * u, 3 * u, 12 * u);
                path.quadTo(10.8f * u, 10.8f * u, 12 * u, 3 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case SEARCH:
                c.drawCircle(10.5f * u, 10.5f * u, 6.2f * u, stroke);
                c.drawLine(15.2f * u, 15.2f * u, 20 * u, 20 * u, stroke);
                break;
            case START_APPS:
                for (int r = 0; r < 3; r++) {
                    for (int col = 0; col < 3; col++) {
                        rf.set((4.5f + col * 5.6f) * u, (4.5f + r * 5.6f) * u,
                                (8.3f + col * 5.6f) * u, (8.3f + r * 5.6f) * u);
                        c.drawRoundRect(rf, 1.1f * u, 1.1f * u, fill);
                    }
                }
                break;
            case NAV_BACK:
                path.moveTo(15.5f * u, 5.5f * u);
                path.lineTo(7 * u, 12 * u);
                path.lineTo(15.5f * u, 18.5f * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case NAV_HOME:
                c.drawCircle(12 * u, 12 * u, 6.3f * u, fill);
                break;
            case NAV_RECENTS:
                rf.set(6 * u, 6 * u, 18 * u, 18 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, fill);
                break;
            case BELL:
                path.moveTo(6 * u, 16 * u);
                path.lineTo(18 * u, 16 * u);
                rf.set(7 * u, 5 * u, 17 * u, 15 * u);
                c.drawArc(rf, 180, 180, false, stroke);
                c.drawLine(7 * u, 10 * u, 6 * u, 16 * u, stroke);
                c.drawLine(17 * u, 10 * u, 18 * u, 16 * u, stroke);
                c.drawLine(5 * u, 16 * u, 19 * u, 16 * u, stroke);
                c.drawCircle(12 * u, 18.8f * u, 1.4f * u, fill);
                break;
            case TRASH:
                c.drawLine(4.5f * u, 7 * u, 19.5f * u, 7 * u, stroke);
                rf.set(7 * u, 7 * u, 17 * u, 20 * u);
                c.drawRoundRect(rf, 1.5f * u, 1.5f * u, stroke);
                c.drawLine(9.5f * u, 4.5f * u, 14.5f * u, 4.5f * u, stroke);
                break;
            case HISTORY:
                rf.set(4.5f * u, 4.5f * u, 19.5f * u, 19.5f * u);
                c.drawArc(rf, -140, 290, false, stroke);
                c.drawLine(12 * u, 8 * u, 12 * u, 12.5f * u, stroke);
                c.drawLine(12 * u, 12.5f * u, 15 * u, 14 * u, stroke);
                path.moveTo(4 * u, 6.5f * u);
                path.lineTo(4.5f * u, 10.5f * u);
                path.lineTo(8.5f * u, 9.8f * u);
                c.drawPath(path, stroke);
                break;
            case LOCK:
                rf.set(5.5f * u, 10.5f * u, 18.5f * u, 20.5f * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                rf.set(8 * u, 4.5f * u, 16 * u, 12.5f * u);
                c.drawArc(rf, 180, 180, false, stroke);
                c.drawLine(8 * u, 8.5f * u, 8 * u, 10.5f * u, stroke);
                c.drawLine(16 * u, 8.5f * u, 16 * u, 10.5f * u, stroke);
                break;
            case RESTART:
                rf.set(5 * u, 5 * u, 19 * u, 19 * u);
                c.drawArc(rf, -45, 270, false, stroke);
                path.moveTo(15.5f * u, 4 * u);
                path.lineTo(19 * u, 7.5f * u);
                path.lineTo(14.5f * u, 8.5f * u);
                c.drawPath(path, stroke);
                break;
            case SCREENSHOT:
                rf.set(4 * u, 6 * u, 20 * u, 18 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, stroke);
                c.drawCircle(12 * u, 12 * u, 2.5f * u, fill);
                break;
            case CLOSE:
                c.drawLine(6.5f * u, 6.5f * u, 17.5f * u, 17.5f * u, stroke);
                c.drawLine(17.5f * u, 6.5f * u, 6.5f * u, 17.5f * u, stroke);
                break;
            case FOLDER:
                path.moveTo(3.5f * u, 7 * u);
                path.lineTo(9.5f * u, 7 * u);
                path.lineTo(11.5f * u, 9.2f * u);
                path.lineTo(20.5f * u, 9.2f * u);
                path.lineTo(20.5f * u, 18.5f * u);
                path.lineTo(3.5f * u, 18.5f * u);
                path.close();
                c.drawPath(path, stroke);
                break;
            case FILE:
                path.moveTo(6 * u, 3.5f * u);
                path.lineTo(14.5f * u, 3.5f * u);
                path.lineTo(18 * u, 7 * u);
                path.lineTo(18 * u, 20.5f * u);
                path.lineTo(6 * u, 20.5f * u);
                path.close();
                c.drawPath(path, stroke);
                break;
            case TROPHY:
                rf.set(7 * u, 4 * u, 17 * u, 13 * u);
                c.drawArc(rf, 0, 180, false, stroke);
                c.drawLine(7 * u, 4 * u, 17 * u, 4 * u, stroke);
                c.drawLine(7 * u, 4 * u, 7 * u, 8.5f * u, stroke);
                c.drawLine(17 * u, 4 * u, 17 * u, 8.5f * u, stroke);
                c.drawLine(12 * u, 13 * u, 12 * u, 18 * u, stroke);
                c.drawLine(8 * u, 19.5f * u, 16 * u, 19.5f * u, stroke);
                break;
            case PREV:
                c.drawLine(6 * u, 6 * u, 6 * u, 18 * u, stroke);
                path.moveTo(18 * u, 6 * u);
                path.lineTo(9 * u, 12 * u);
                path.lineTo(18 * u, 18 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case PLAY:
                path.moveTo(7 * u, 5 * u);
                path.lineTo(19 * u, 12 * u);
                path.lineTo(7 * u, 19 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case PAUSE:
                rf.set(6.5f * u, 5 * u, 10.2f * u, 19 * u);
                c.drawRoundRect(rf, 1 * u, 1 * u, fill);
                rf.set(13.8f * u, 5 * u, 17.5f * u, 19 * u);
                c.drawRoundRect(rf, 1 * u, 1 * u, fill);
                break;
            case NEXT:
                c.drawLine(18 * u, 6 * u, 18 * u, 18 * u, stroke);
                path.moveTo(6 * u, 6 * u);
                path.lineTo(15 * u, 12 * u);
                path.lineTo(6 * u, 18 * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case ETHERNET:
                c.drawLine(4 * u, 12 * u, 20 * u, 12 * u, stroke);
                path.moveTo(8 * u, 8 * u);
                path.lineTo(4 * u, 12 * u);
                path.lineTo(8 * u, 16 * u);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(16 * u, 8 * u);
                path.lineTo(20 * u, 12 * u);
                path.lineTo(16 * u, 16 * u);
                c.drawPath(path, stroke);
                break;
            case CHECK:
                path.moveTo(5 * u, 12.5f * u);
                path.lineTo(10 * u, 17.5f * u);
                path.lineTo(19.5f * u, 7 * u);
                c.drawPath(path, stroke);
                break;
            case RESIZE:
                c.drawLine(5 * u, 19 * u, 19 * u, 5 * u, stroke);
                path.moveTo(13 * u, 5 * u);
                path.lineTo(19 * u, 5 * u);
                path.lineTo(19 * u, 11 * u);
                c.drawPath(path, stroke);
                break;
            case DESKTOP_TOOLS:
                path.moveTo(6 * u, 5 * u);
                path.lineTo(6 * u, 19 * u);
                path.lineTo(10.5f * u, 15.2f * u);
                path.lineTo(14 * u, 19.5f * u);
                path.lineTo(15.8f * u, 18 * u);
                path.lineTo(12.2f * u, 13.8f * u);
                path.lineTo(17 * u, 13.2f * u);
                path.close();
                c.drawPath(path, fill);
                // Small sparkle star top-right
                path.reset();
                path.moveTo(19 * u, 3 * u);
                path.lineTo(19.9f * u, 5.6f * u);
                path.lineTo(22.5f * u, 6.5f * u);
                path.lineTo(19.9f * u, 7.4f * u);
                path.lineTo(19 * u, 10 * u);
                path.lineTo(18.1f * u, 7.4f * u);
                path.lineTo(15.5f * u, 6.5f * u);
                path.lineTo(18.1f * u, 5.6f * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case MONITOR:
                c.drawRoundRect(new RectF(3 * u, 4.5f * u, 21 * u, 16.5f * u), 2 * u, 2 * u, fill);
                c.drawRect(10 * u, 16.5f * u, 14 * u, 19 * u, fill);
                c.drawRoundRect(new RectF(7.5f * u, 18.5f * u, 16.5f * u, 20.3f * u), 1 * u, 1 * u, fill);
                break;
            case EDIT_TILES:
                c.drawRoundRect(new RectF(4 * u, 4 * u, 11 * u, 11 * u), 1.5f * u, 1.5f * u, fill);
                c.drawRoundRect(new RectF(13 * u, 4 * u, 20 * u, 11 * u), 1.5f * u, 1.5f * u, fill);
                c.drawRoundRect(new RectF(4 * u, 13 * u, 11 * u, 20 * u), 1.5f * u, 1.5f * u, fill);
                c.drawLine(13.5f * u, 19.5f * u, 19.5f * u, 13.5f * u, stroke);
                break;
            case HOTSPOT:
                c.drawCircle(12 * u, 12.5f * u, 2 * u, fill);
                c.drawArc(new RectF(7.5f * u, 8 * u, 16.5f * u, 17 * u), -210, 240, false, stroke);
                c.drawArc(new RectF(4 * u, 4.5f * u, 20 * u, 20.5f * u), -215, 250, false, stroke);
                break;
            case QR:
                c.drawRect(4 * u, 4 * u, 9.5f * u, 9.5f * u, stroke);
                c.drawRect(14.5f * u, 4 * u, 20 * u, 9.5f * u, stroke);
                c.drawRect(4 * u, 14.5f * u, 9.5f * u, 20 * u, stroke);
                c.drawRect(14.5f * u, 14.5f * u, 17 * u, 17 * u, fill);
                c.drawRect(17.5f * u, 17.5f * u, 20 * u, 20 * u, fill);
                break;
            case MIC:
                c.drawRoundRect(new RectF(9 * u, 4 * u, 15 * u, 13.5f * u), 3 * u, 3 * u, stroke);
                c.drawArc(new RectF(6 * u, 8 * u, 18 * u, 17 * u), 0, 180, false, stroke);
                c.drawLine(12 * u, 17 * u, 12 * u, 20.5f * u, stroke);
                c.drawLine(9 * u, 20.5f * u, 15 * u, 20.5f * u, stroke);
                break;
            case CALC:
                c.drawRoundRect(new RectF(4.5f * u, 3.5f * u, 19.5f * u, 20.5f * u), 2 * u, 2 * u, stroke);
                c.drawLine(7.5f * u, 8 * u, 11 * u, 8 * u, stroke);
                c.drawLine(9.2f * u, 6.3f * u, 9.2f * u, 9.7f * u, stroke);
                c.drawLine(13.5f * u, 8 * u, 16.5f * u, 8 * u, stroke);
                c.drawLine(7.8f * u, 13.8f * u, 10.6f * u, 16.6f * u, stroke);
                c.drawLine(10.6f * u, 13.8f * u, 7.8f * u, 16.6f * u, stroke);
                c.drawLine(13.5f * u, 14.2f * u, 16.5f * u, 14.2f * u, stroke);
                c.drawLine(13.5f * u, 16.5f * u, 16.5f * u, 16.5f * u, stroke);
                break;
            case SOUND_SLIDERS:
                c.drawLine(4 * u, 7 * u, 20 * u, 7 * u, stroke);
                c.drawLine(4 * u, 12 * u, 20 * u, 12 * u, stroke);
                c.drawLine(4 * u, 17 * u, 20 * u, 17 * u, stroke);
                c.drawCircle(9 * u, 7 * u, 2 * u, fill);
                c.drawCircle(15 * u, 12 * u, 2 * u, fill);
                c.drawCircle(10 * u, 17 * u, 2 * u, fill);
                break;
            case CHEVRON_RIGHT:
                path.moveTo(9 * u, 6 * u);
                path.lineTo(15 * u, 12 * u);
                path.lineTo(9 * u, 18 * u);
                c.drawPath(path, stroke);
                break;
            case ARROW_BACK:
                c.drawLine(19 * u, 12 * u, 5 * u, 12 * u, stroke);
                path.moveTo(11 * u, 6 * u);
                path.lineTo(5 * u, 12 * u);
                path.lineTo(11 * u, 18 * u);
                c.drawPath(path, stroke);
                break;
            case VIEW_CATEGORY:
                c.drawRoundRect(new RectF(4 * u, 4 * u, 10.5f * u, 10.5f * u), 2 * u, 2 * u, fill);
                c.drawRoundRect(new RectF(13.5f * u, 4 * u, 20 * u, 10.5f * u), 2 * u, 2 * u, fill);
                c.drawRoundRect(new RectF(4 * u, 13.5f * u, 10.5f * u, 20 * u), 2 * u, 2 * u, fill);
                c.drawRoundRect(new RectF(13.5f * u, 13.5f * u, 20 * u, 20 * u), 2 * u, 2 * u, fill);
                break;
            case VIEW_GRID:
                for (int r = 0; r < 3; r++) {
                    for (int col = 0; col < 3; col++) {
                        c.drawCircle((6 + col * 6) * u, (6 + r * 6) * u, 1.8f * u, fill);
                    }
                }
                break;
            case VIEW_LIST:
                c.drawLine(5 * u, 7 * u, 19 * u, 7 * u, stroke);
                c.drawLine(5 * u, 12 * u, 19 * u, 12 * u, stroke);
                c.drawLine(5 * u, 17 * u, 19 * u, 17 * u, stroke);
                break;
            case WALLPAPER:
                c.drawRoundRect(new RectF(4 * u, 4 * u, 20 * u, 20 * u), 3 * u, 3 * u, stroke);
                path.moveTo(5.5f * u, 17 * u);
                path.lineTo(10 * u, 12 * u);
                path.lineTo(13.5f * u, 15.5f * u);
                path.lineTo(16 * u, 13 * u);
                path.lineTo(18.5f * u, 17 * u);
                path.close();
                c.drawPath(path, fill);
                c.drawCircle(9 * u, 8.5f * u, 1.6f * u, fill);
                break;
            case CALENDAR:
                c.drawRoundRect(new RectF(4 * u, 5.5f * u, 20 * u, 20 * u), 2.5f * u, 2.5f * u, stroke);
                c.drawLine(4 * u, 10 * u, 20 * u, 10 * u, stroke);
                c.drawLine(8 * u, 3.5f * u, 8 * u, 7 * u, stroke);
                c.drawLine(16 * u, 3.5f * u, 16 * u, 7 * u, stroke);
                break;
            case ARROW_UP_RIGHT:
                c.drawLine(7 * u, 17 * u, 17 * u, 7 * u, stroke);
                path.moveTo(9 * u, 7 * u);
                path.lineTo(17 * u, 7 * u);
                path.lineTo(17 * u, 15 * u);
                c.drawPath(path, stroke);
                break;
        }
        c.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        stroke.setAlpha(alpha);
        fill.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        stroke.setColorFilter(colorFilter);
        fill.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
