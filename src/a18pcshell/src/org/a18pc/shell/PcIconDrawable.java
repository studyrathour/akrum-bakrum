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
    public static final int SETTINGS_FILLED = 63;
    public static final int WIFI_OFF = 64;
    public static final int BLUETOOTH_OFF = 65;
    public static final int ROTATE_BOX = 66;
    public static final int BATTERY_SAVER_FILLED = 67;
    public static final int ALARM_FILLED = 68;
    public static final int HOME_FILLED = 69;
    public static final int SCREEN_CAPTURE = 70;
    public static final int WIFI_BAR_1 = 71;
    public static final int WIFI_BAR_2 = 72;
    public static final int WIFI_BAR_3 = 73;
    public static final int LOCK_FILLED = 74;
    public static final int REFRESH = 75;
    public static final int PLUS = 76;
    public static final int CHEVRON_UP = 77;
    public static final int HEADPHONES = 78;
    public static final int PHONE_CALL = 79;
    public static final int SPEAKER = 80;
    public static final int SPEAKER_OFF = 81;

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
                for (int i = 0; i < 32; i++) {
                    double angle = i * Math.PI / 16;
                    float radius = (i % 4 < 2 ? 9.5f : 7.2f) * u;
                    float x = 12 * u + (float) Math.cos(angle) * radius;
                    float y = 12 * u + (float) Math.sin(angle) * radius;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, stroke);
                c.drawCircle(12 * u, 12 * u, 3.2f * u, stroke);
                break;
            case POWER:
                stroke.setStrokeWidth(2.2f * u);
                rf.set(4.8f * u, 4.8f * u, 19.2f * u, 19.2f * u);
                c.drawArc(rf, -55, 290, false, stroke);
                c.drawLine(12 * u, 2.8f * u, 12 * u, 11.2f * u, stroke);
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
                path.setFillType(Path.FillType.EVEN_ODD);
                path.addCircle(12 * u, 12 * u, 8.8f * u, Path.Direction.CW);
                rf.set(7.4f * u, 10.6f * u, 16.6f * u, 13.4f * u);
                path.addRoundRect(rf, 1.2f * u, 1.2f * u, Path.Direction.CW);
                c.drawPath(path, fill);
                path.setFillType(Path.FillType.WINDING);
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
            case SETTINGS_FILLED:
                path.setFillType(Path.FillType.EVEN_ODD);
                for (int i = 0; i < 32; i++) {
                    double angle = i * Math.PI / 16 - Math.PI / 16;
                    float radius = (i % 4 < 2 ? 9.6f : 7.0f) * u;
                    float x = 12 * u + (float) Math.cos(angle) * radius;
                    float y = 12 * u + (float) Math.sin(angle) * radius;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                path.addCircle(12 * u, 12 * u, 3.1f * u, Path.Direction.CW);
                c.drawPath(path, fill);
                path.setFillType(Path.FillType.WINDING);
                break;
            case WIFI_OFF:
                rf.set(2.5f * u, 5 * u, 21.5f * u, 24 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                rf.set(6 * u, 9 * u, 18 * u, 21 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                rf.set(9.2f * u, 12.6f * u, 14.8f * u, 18.2f * u);
                c.drawArc(rf, -135, 90, false, stroke);
                c.drawCircle(12 * u, 18.5f * u, 1.4f * u, fill);
                c.drawLine(4.5f * u, 4.5f * u, 19.5f * u, 19.5f * u, stroke);
                break;
            case BLUETOOTH_OFF:
                path.moveTo(12 * u, 11.2f * u);
                path.lineTo(12 * u, 3 * u);
                path.lineTo(17 * u, 7.5f * u);
                path.lineTo(13.2f * u, 11f * u);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(12 * u, 13 * u);
                path.lineTo(12 * u, 21 * u);
                path.lineTo(16.6f * u, 16.8f * u);
                c.drawPath(path, stroke);
                c.drawLine(12 * u, 12 * u, 7 * u, 16.5f * u, stroke);
                c.drawLine(4.5f * u, 4.5f * u, 19.5f * u, 19.5f * u, stroke);
                break;
            case ROTATE_BOX:
                // Exact CapivaOS auto-rotate: opposing corner arrows wrapping diagonally
                path.moveTo(5.5f * u, 12 * u);
                path.lineTo(12 * u, 5.5f * u);
                path.lineTo(18.5f * u, 12 * u);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(18.5f * u, 8 * u);
                path.lineTo(18.5f * u, 12 * u);
                path.lineTo(14.5f * u, 12 * u);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(18.5f * u, 12 * u);
                path.lineTo(12 * u, 18.5f * u);
                path.lineTo(5.5f * u, 12 * u);
                c.drawPath(path, stroke);
                path.reset();
                path.moveTo(5.5f * u, 16 * u);
                path.lineTo(5.5f * u, 12 * u);
                path.lineTo(9.5f * u, 12 * u);
                c.drawPath(path, stroke);
                break;
            case BATTERY_SAVER_FILLED:
                path.setFillType(Path.FillType.EVEN_ODD);
                rf.set(3.2f * u, 7 * u, 18.8f * u, 17 * u);
                path.addRoundRect(rf, 2.2f * u, 2.2f * u, Path.Direction.CW);
                rf.set(19.4f * u, 9.8f * u, 21.4f * u, 14.2f * u);
                path.addRoundRect(rf, 0.9f * u, 0.9f * u, Path.Direction.CW);
                // '+' cutout
                rf.set(8.3f * u, 11.1f * u, 13.7f * u, 12.9f * u);
                path.addRect(rf, Path.Direction.CW);
                rf.set(10.1f * u, 9.3f * u, 11.9f * u, 14.7f * u);
                path.addRect(rf, Path.Direction.CW);
                c.drawPath(path, fill);
                path.setFillType(Path.FillType.WINDING);
                break;
            case ALARM_FILLED:
                path.setFillType(Path.FillType.EVEN_ODD);
                path.addCircle(12 * u, 13 * u, 7.6f * u, Path.Direction.CW);
                // Clock hands cutout
                rf.set(11.1f * u, 8.6f * u, 12.9f * u, 13.8f * u);
                path.addRoundRect(rf, 0.8f * u, 0.8f * u, Path.Direction.CW);
                path.moveTo(12 * u, 12.1f * u);
                path.lineTo(15.6f * u, 14.4f * u);
                path.lineTo(14.7f * u, 15.8f * u);
                path.lineTo(11.1f * u, 13.5f * u);
                path.close();
                c.drawPath(path, fill);
                path.setFillType(Path.FillType.WINDING);
                // Ears
                stroke.setStrokeWidth(2.1f * u);
                c.drawLine(4.6f * u, 6.8f * u, 7.8f * u, 4.1f * u, stroke);
                c.drawLine(19.4f * u, 6.8f * u, 16.2f * u, 4.1f * u, stroke);
                break;
            case HOME_FILLED:
                path.moveTo(4.2f * u, 11.2f * u);
                path.lineTo(12 * u, 4.2f * u);
                path.lineTo(19.8f * u, 11.2f * u);
                path.lineTo(19.8f * u, 19.6f * u);
                path.lineTo(14.5f * u, 19.6f * u);
                path.lineTo(14.5f * u, 13.6f * u);
                path.lineTo(9.5f * u, 13.6f * u);
                path.lineTo(9.5f * u, 19.6f * u);
                path.lineTo(4.2f * u, 19.6f * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case SCREEN_CAPTURE:
                c.drawCircle(12 * u, 12 * u, 3.6f * u, fill);
                stroke.setStrokeWidth(2.1f * u);
                rf.set(4.0f * u, 4.0f * u, 20.0f * u, 20.0f * u);
                c.drawArc(rf, -46, 92, false, stroke);
                c.drawArc(rf, 134, 92, false, stroke);
                break;
            case WIFI_BAR_1:
            case WIFI_BAR_2:
            case WIFI_BAR_3: {
                int level = type == WIFI_BAR_1 ? 1 : (type == WIFI_BAR_2 ? 2 : 3);
                int baseColor = stroke.getColor();
                int dimColor = (baseColor & 0x00FFFFFF) | 0x48000000;
                stroke.setColor(level >= 3 ? baseColor : dimColor);
                rf.set(2.5f * u, 5 * u, 21.5f * u, 24 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                stroke.setColor(level >= 2 ? baseColor : dimColor);
                rf.set(6 * u, 9 * u, 18 * u, 21 * u);
                c.drawArc(rf, -135, 90, false, stroke);
                stroke.setColor(level >= 1 ? baseColor : dimColor);
                rf.set(9.2f * u, 12.6f * u, 14.8f * u, 18.2f * u);
                c.drawArc(rf, -135, 90, false, stroke);
                stroke.setColor(baseColor);
                c.drawCircle(12 * u, 18.5f * u, 1.4f * u, fill);
                break;
            }
            case LOCK_FILLED:
                rf.set(6 * u, 10.5f * u, 18 * u, 20 * u);
                c.drawRoundRect(rf, 2 * u, 2 * u, fill);
                stroke.setStrokeWidth(2.0f * u);
                rf.set(8.5f * u, 4.5f * u, 15.5f * u, 12 * u);
                c.drawArc(rf, 180, 180, false, stroke);
                c.drawLine(8.5f * u, 8.2f * u, 8.5f * u, 11 * u, stroke);
                c.drawLine(15.5f * u, 8.2f * u, 15.5f * u, 11 * u, stroke);
                break;
            case REFRESH:
                rf.set(5 * u, 5 * u, 19 * u, 19 * u);
                c.drawArc(rf, -50, 285, false, stroke);
                path.moveTo(15.8f * u, 4.2f * u);
                path.lineTo(19.6f * u, 7.6f * u);
                path.lineTo(15.2f * u, 9.2f * u);
                c.drawPath(path, stroke);
                break;
            case PLUS:
                stroke.setStrokeWidth(2.1f * u);
                c.drawLine(12 * u, 5.5f * u, 12 * u, 18.5f * u, stroke);
                c.drawLine(5.5f * u, 12 * u, 18.5f * u, 12 * u, stroke);
                break;
            case CHEVRON_UP:
                path.moveTo(6.5f * u, 14.5f * u);
                path.lineTo(12 * u, 9 * u);
                path.lineTo(17.5f * u, 14.5f * u);
                c.drawPath(path, stroke);
                break;
            case HEADPHONES:
                rf.set(5 * u, 5 * u, 19 * u, 19 * u);
                c.drawArc(rf, 180, 180, false, stroke);
                rf.set(4.5f * u, 12 * u, 8.5f * u, 19 * u);
                c.drawRoundRect(rf, 1.5f * u, 1.5f * u, fill);
                rf.set(15.5f * u, 12 * u, 19.5f * u, 19 * u);
                c.drawRoundRect(rf, 1.5f * u, 1.5f * u, fill);
                break;
            case PHONE_CALL:
                path.moveTo(6.5f * u, 4.5f * u);
                path.lineTo(9.5f * u, 4.5f * u);
                path.lineTo(10.8f * u, 8.5f * u);
                path.lineTo(8.5f * u, 10.2f * u);
                path.quadTo(10.5f * u, 14 * u, 13.8f * u, 15.5f * u);
                path.lineTo(15.5f * u, 13.2f * u);
                path.lineTo(19.5f * u, 14.5f * u);
                path.lineTo(19.5f * u, 17.5f * u);
                path.quadTo(19.5f * u, 19.5f * u, 17.2f * u, 19.5f * u);
                path.quadTo(4.5f * u, 19.5f * u, 4.5f * u, 6.8f * u);
                path.quadTo(4.5f * u, 4.5f * u, 6.5f * u, 4.5f * u);
                path.close();
                c.drawPath(path, fill);
                break;
            case SPEAKER:
                path.moveTo(4.5f * u, 9.5f * u);
                path.lineTo(8.5f * u, 9.5f * u);
                path.lineTo(13 * u, 5.5f * u);
                path.lineTo(13 * u, 18.5f * u);
                path.lineTo(8.5f * u, 14.5f * u);
                path.lineTo(4.5f * u, 14.5f * u);
                path.close();
                c.drawPath(path, fill);
                rf.set(13.2f * u, 8.8f * u, 17.5f * u, 15.2f * u);
                c.drawArc(rf, -55, 110, false, stroke);
                rf.set(12.2f * u, 6.2f * u, 20.5f * u, 17.8f * u);
                c.drawArc(rf, -55, 110, false, stroke);
                break;
            case SPEAKER_OFF:
                path.moveTo(4.5f * u, 9.5f * u);
                path.lineTo(8.5f * u, 9.5f * u);
                path.lineTo(13 * u, 5.5f * u);
                path.lineTo(13 * u, 18.5f * u);
                path.lineTo(8.5f * u, 14.5f * u);
                path.lineTo(4.5f * u, 14.5f * u);
                path.close();
                c.drawPath(path, fill);
                c.drawLine(15.5f * u, 9.2f * u, 20.5f * u, 14.8f * u, stroke);
                c.drawLine(20.5f * u, 9.2f * u, 15.5f * u, 14.8f * u, stroke);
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
