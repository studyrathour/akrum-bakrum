package org.a18pc.shell;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

import java.io.InputStream;

/**
 * Exact design tokens from the user's Golden Gate Android 18 Desktop design:
 * - Blue iris (Dark default & Light)
 * - Golden Gate / Rose (Dark & Light)
 * - Bundled Google Sans TTF fonts (400 Regular, 500 Medium, 600 SemiBold)
 * - Bundled Blue iris & Golden Gate wallpapers
 */
public final class PcTheme {
    public final boolean dark;
    public final boolean light;
    public final boolean rose;
    public final boolean glass;

    public final int bg;
    public final int low;
    public final int high;
    public final int surface;
    public final int container;
    public final int soft;
    public final int accent;
    public final int onAccent;
    public final int ink;
    public final int dim;
    public final int taskBg;
    public final int keyBg;
    public final int keyInk;
    public final int clockFace;
    public final int clockMinute;
    public final int clockHour;
    public final int clockDot;
    public final int stroke;
    public final int shade;

    // Convenience aliases used across existing views
    public final int panelBg;
    public final int panelStroke;
    public final int barBg;
    public final int barStroke;
    public final int tileInactiveBg;
    public final int tileInactiveIconBg;
    public final int tileDisabledBg;
    public final int activeBg;
    public final int activeText;
    public final int textPrimary;
    public final int textMuted;
    public final int chipBg;
    public final int badgeBg;
    public final int badgeText;
    public final int searchBg;

    private static Typeface sFontRegular;
    private static Typeface sFontMedium;
    private static Typeface sFontSemiBold;
    private static Bitmap sWallBlue;
    private static Bitmap sWallGolden;

    private PcTheme(boolean light, boolean rose, boolean glass,
                    int bg, int low, int high, int accent, int onAccent,
                    int ink, int dim, int taskBg, int keyBg, int keyInk,
                    int clockFace, int clockMinute, int clockHour, int clockDot) {
        this.dark = !light;
        this.light = light;
        this.rose = rose;
        this.glass = glass;
        this.bg = bg;
        this.low = low;
        this.high = high;
        this.accent = accent;
        this.onAccent = onAccent;
        this.ink = ink;
        this.dim = dim;
        this.taskBg = taskBg;
        this.keyBg = keyBg;
        this.keyInk = keyInk;
        this.clockFace = clockFace;
        this.clockMinute = clockMinute;
        this.clockHour = clockHour;
        this.clockDot = clockDot;

        // Exact CSS color-mix derivations (mix(a, b, t) = a*t + b*(1-t))
        this.surface = light ? mix(bg, 0xFFFFFFFF, 0.68f) : mix(bg, 0xFF111C2B, 0.70f);
        this.container = mix(low, bg, 0.64f);
        this.soft = mix(ink, surface, 0.08f);
        this.stroke = light ? 0x24142746 : 0x2890B2ED;
        this.shade = 0x45020811;

        this.panelBg = surface;
        this.panelStroke = stroke;
        this.barBg = taskBg;
        this.barStroke = light ? 0x1A142746 : 0x14FFFFFF;
        this.tileInactiveBg = low;
        this.tileInactiveIconBg = low;
        this.tileDisabledBg = withAlpha(low, 0xAA);
        this.activeBg = accent;
        this.activeText = onAccent;
        this.textPrimary = ink;
        this.textMuted = dim;
        this.chipBg = light ? 0x14142746 : 0x1F95BCF0;
        this.badgeBg = 0xFFE3C9FD;
        this.badgeText = 0xFF142746;
        this.searchBg = container;
    }

    private static int sysColor(Context ctx, String name, int fallback) {
        if (android.os.Build.VERSION.SDK_INT < 31) return fallback;
        try {
            int id = ctx.getResources().getIdentifier(name, "color", "android");
            if (id != 0) return ctx.getColor(id);
        } catch (Throwable ignored) {}
        return fallback;
    }

    public static PcTheme of(Context ctx) {
        boolean light = PcConfig.isLightTheme(ctx);
        boolean rose = PcConfig.getPalette(ctx) == PcConfig.PALETTE_GOLDEN_GATE;
        boolean glass = PcConfig.isGlassEnabled(ctx);

        if (rose) {
            if (!light) {
                return new PcTheme(false, true, glass,
                        0xFF41243E, 0xFF28172B, 0xFF573051, 0xFFFFB7D8, 0xFF5C1238,
                        0xFFFFEDFA, 0xFFE5C6DD, 0xFF12141C, 0xFF30323D, 0xFFC8CBD7,
                        0xFFFFDFED, 0xFFB74870, 0xFF541039, 0xFFD682B2);
            } else {
                return new PcTheme(true, true, glass,
                        0xFFFFE5F1, 0xFFFFF6FA, 0xFFFFDAEA, 0xFF9C396E, 0xFFFFFFFF,
                        0xFF431730, 0xFF70405A, 0xFFEDF1FA, 0xFFD5DBE9, 0xFF3C4450,
                        0xFFFFDFED, 0xFFB74870, 0xFF541039, 0xFFD682B2);
            }
        }

        // Android 18 Material You / Dynamic Color grading (live wallpaper palette with Blue iris fallback)
        if (!light) {
            int bg = sysColor(ctx, "system_neutral1_900", 0xFF102951);
            int low = sysColor(ctx, "system_neutral1_1000", 0xFF061B3B);
            int high = sysColor(ctx, "system_neutral1_800", 0xFF1B3961);
            int accent = sysColor(ctx, "system_accent1_200", 0xFF90BEFF);
            int onAccent = sysColor(ctx, "system_accent1_900", 0xFF002E60);
            int ink = sysColor(ctx, "system_neutral1_100", 0xFFE3EBFF);
            int dim = sysColor(ctx, "system_neutral2_200", 0xFFB9CEEF);
            int taskBg = mix(low, bg, 0.72f);
            int keyBg = mix(high, ink, 0.84f);
            int keyInk = sysColor(ctx, "system_neutral2_100", 0xFFC8CBD7);
            int clockFace = sysColor(ctx, "system_accent1_100", 0xFFD1E3FF);
            int clockMinute = sysColor(ctx, "system_accent1_500", 0xFF3765BC);
            int clockHour = sysColor(ctx, "system_accent1_900", 0xFF09214D);
            int clockDot = sysColor(ctx, "system_accent2_300", 0xFF648CDD);
            return new PcTheme(false, false, glass,
                    bg, low, high, accent, onAccent, ink, dim, taskBg, keyBg, keyInk,
                    clockFace, clockMinute, clockHour, clockDot);
        } else {
            int bg = sysColor(ctx, "system_neutral1_50", 0xFFE2EBFF);
            int low = sysColor(ctx, "system_neutral1_0", 0xFFF6F9FF);
            int high = sysColor(ctx, "system_neutral1_100", 0xFFD3E1FD);
            int accent = sysColor(ctx, "system_accent1_600", 0xFF245DB0);
            int onAccent = sysColor(ctx, "system_accent1_0", 0xFFFFFFFF);
            int ink = sysColor(ctx, "system_neutral1_900", 0xFF142746);
            int dim = sysColor(ctx, "system_neutral2_700", 0xFF384F73);
            int taskBg = mix(low, bg, 0.70f);
            int keyBg = sysColor(ctx, "system_neutral2_100", 0xFFD5DBE9);
            int keyInk = sysColor(ctx, "system_neutral2_700", 0xFF3C4450);
            int clockFace = sysColor(ctx, "system_accent1_100", 0xFFEBF1FF);
            int clockMinute = sysColor(ctx, "system_accent1_600", 0xFF3165B8);
            int clockHour = sysColor(ctx, "system_accent1_900", 0xFF092145);
            int clockDot = sysColor(ctx, "system_accent2_400", 0xFF5782DA);
            return new PcTheme(true, false, glass,
                    bg, low, high, accent, onAccent, ink, dim, taskBg, keyBg, keyInk,
                    clockFace, clockMinute, clockHour, clockDot);
        }
    }

    public static Typeface font(Context ctx, int weight) {
        try {
            if (sFontRegular == null) {
                sFontRegular = Typeface.createFromAsset(ctx.getAssets(), "fonts/google_sans_regular.ttf");
                sFontMedium = Typeface.createFromAsset(ctx.getAssets(), "fonts/google_sans_medium.ttf");
                sFontSemiBold = Typeface.createFromAsset(ctx.getAssets(), "fonts/google_sans_semibold.ttf");
            }
            if (weight >= 600 && sFontSemiBold != null) return sFontSemiBold;
            if (weight >= 500 && sFontMedium != null) return sFontMedium;
            if (sFontRegular != null) return sFontRegular;
        } catch (Throwable ignored) {}
        return weight >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    public static Bitmap wallpaper(Context ctx, int idx) {
        try {
            if (idx == PcConfig.PALETTE_GOLDEN_GATE) {
                if (sWallGolden == null) {
                    try (InputStream is = ctx.getAssets().open("wallpapers/golden_gate.jpg")) {
                        sWallGolden = BitmapFactory.decodeStream(is);
                    }
                }
                return sWallGolden;
            } else {
                if (sWallBlue == null) {
                    try (InputStream is = ctx.getAssets().open("wallpapers/blue_iris.jpg")) {
                        sWallBlue = BitmapFactory.decodeStream(is);
                    }
                }
                return sWallBlue;
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean applySystemWallpaper(Context ctx, int idx) {
        try {
            String asset = idx == PcConfig.PALETTE_GOLDEN_GATE
                    ? "wallpapers/golden_gate.jpg" : "wallpapers/blue_iris.jpg";
            WallpaperManager wm = WallpaperManager.getInstance(ctx);
            try (InputStream is = ctx.getAssets().open(asset)) {
                wm.setStream(is);
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable roundedRect(int fill, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
            d.setStroke(strokePx, strokeColor);
        }
        return d;
    }

    public static GradientDrawable roundedRect(int fill, float radiusPx) {
        return roundedRect(fill, radiusPx, Color.TRANSPARENT, 0);
    }

    public static GradientDrawable asymmetricRect(int fill, float tl, float tr, float br, float bl) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return d;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int mix(int a, int b, float t) {
        float u = 1f - t;
        int r = Math.round(Color.red(a) * t + Color.red(b) * u);
        int g = Math.round(Color.green(a) * t + Color.green(b) * u);
        int bl = Math.round(Color.blue(a) * t + Color.blue(b) * u);
        return Color.rgb(r, g, bl);
    }
}
