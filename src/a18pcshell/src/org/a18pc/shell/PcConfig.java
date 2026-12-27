package org.a18pc.shell;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Configuration store matching the Golden Gate Android 18 Desktop UI spec:
 * - 3 Desktop Modes: Standard Android, Single Bar, Dock (+ Auto-hide Dock)
 * - 3 App Launchers: Start menu (Category / Grid / List), Classic Launchpad, Modern library
 * - 2 Palettes (Blue iris / Golden Gate) x Light / Dark + Night Light
 * - Quick Settings active/hidden tile lists + widget/shortcut visibility
 */
public final class PcConfig {
    public static final String ACTION_CONFIG_CHANGED = "org.a18pc.shell.ACTION_CONFIG_CHANGED";
    public static final String PREFS = "a18pc_shell_prefs";

    // Legacy Settings.Secure keys (synced for compatibility)
    public static final String KEY_SINGLE_BAR = "pc_single_bar";
    public static final String KEY_CLASSIC_BAR = "pc_classic_bar";
    public static final String KEY_BAR_DOCK = "pc_bar_dock";
    public static final String KEY_SEPARATE_SHADE = "pc_separate_shade";
    public static final String KEY_NAV_BUTTONS_START = "pc_nav_buttons_start";
    public static final String KEY_TASKBAR_SIZE = "pc_taskbar_size";
    public static final String KEY_BAR_GLASS = "pc_bar_glass";
    public static final String KEY_BAR_OPAQUE_MAX = "pc_bar_opaque_maximized";

    // Golden Gate Android 18 Desktop keys
    public static final String KEY_OVERLAY_BARS_ENABLED = "a18pc_overlay_bars_enabled";
    public static final String KEY_DESKTOP_MODE = "gg_desktop_mode";     // 0=standard, 1=single, 2=dock
    public static final String KEY_LAUNCHER_STYLE = "gg_launcher_style"; // 0=start, 1=classic, 2=modern
    public static final String KEY_START_VIEW = "gg_start_view";         // 0=category, 1=grid, 2=list
    public static final String KEY_DOCK_AUTOHIDE = "gg_dock_autohide";
    public static final String KEY_THEME_LIGHT = "gg_theme_light";
    public static final String KEY_THEME_PALETTE = "gg_theme_palette";   // 0=blue_iris, 1=golden_gate
    public static final String KEY_WALLPAPER_IDX = "gg_wallpaper_idx";   // 0=blue_iris, 1=golden_gate
    public static final String KEY_NIGHT_LIGHT = "gg_night_light";
    public static final String KEY_HIDE_WIDGETS = "gg_hide_widgets";
    public static final String KEY_HIDE_SHORTCUTS = "gg_hide_shortcuts";
    public static final String KEY_THEME_MODE = "pc_qs_theme_mode";
    public static final String KEY_QS_PRESET = "pc_qs_layout_preset";
    public static final String KEY_QS_LOCK_CONNECTIVITY = "pc_qs_lock_connectivity";
    public static final String KEY_START_COLUMNS = "pc_start_columns";
    public static final String KEY_PINNED_APPS = "pc_pinned_apps";
    public static final String KEY_QS_TILES_ORDER = "gg_qs_tiles_active";
    public static final String KEY_QS_TILE_WIDE_SET = "pc_qs_tile_wide_set";
    public static final String KEY_QUICK_NOTE = "gg_quick_note";

    // Desktop modes (exact 3 modes from site)
    public static final int MODE_STANDARD = 0;   // Standard Android (top 35dp + bottom 62dp)
    public static final int MODE_SINGLE_BAR = 1; // Single Bar (no top bar; tray+clock in bottom 62dp)
    public static final int MODE_DOCK = 2;       // Dock (top 36dp menu bar + floating 62dp pill dock)
    // Back-compat aliases
    public static final int MODE_TWO_BARS = MODE_STANDARD;
    public static final int MODE_CLASSIC = MODE_DOCK;

    // App launcher styles (exact 3 launchers from site)
    public static final int LAUNCHER_START = 0;   // Start menu (616dp, Category/Grid/List)
    public static final int LAUNCHER_CLASSIC = 1; // Classic Launchpad (full-screen paged grid)
    public static final int LAUNCHER_MODERN = 2;  // Modern library (500dp, sticky filter chips)

    // Start menu sub-views
    public static final int VIEW_CATEGORY = 0;
    public static final int VIEW_GRID = 1;
    public static final int VIEW_LIST = 2;

    // Palettes / Wallpapers
    public static final int PALETTE_BLUE_IRIS = 0;
    public static final int PALETTE_GOLDEN_GATE = 1;

    public static final String[] DESKTOP_MODE_NAMES = {
            "Standard Android", "Single Bar", "Dock"
    };
    public static final String[] LAUNCHER_STYLE_NAMES = {
            "Start menu", "Classic Launchpad", "Modern library"
    };

    // Exact Quick Settings default 12 tiles + 4 hidden tiles from site
    public static final String[] DEFAULT_TILES = new String[] {
            "note", "record", "dnd", "cast",
            "airplane", "hotspot", "saver", "dark",
            "qr", "mic", "video", "calc"
    };
    public static final String[] ALL_OPTIONAL_TILES = new String[] {
            "note", "record", "dnd", "cast",
            "airplane", "hotspot", "saver", "dark",
            "qr", "mic", "video", "calc",
            "night", "audio", "style", "calendar"
    };

    public static final String[] DEFAULT_WIDE_TILES = new String[] {
            "wifi", "bluetooth"
    };

    private PcConfig() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int getInt(Context ctx, String key, int def) {
        try {
            return Settings.Secure.getInt(ctx.getContentResolver(), key);
        } catch (Settings.SettingNotFoundException | SecurityException ignored) {
            return prefs(ctx).getInt(key, def);
        }
    }

    public static boolean getBool(Context ctx, String key, boolean def) {
        return getInt(ctx, key, def ? 1 : 0) != 0;
    }

    public static void putInt(Context ctx, String key, int val) {
        prefs(ctx).edit().putInt(key, val).apply();
        try {
            Settings.Secure.putInt(ctx.getContentResolver(), key, val);
        } catch (SecurityException ignored) {
        }
    }

    public static void putBool(Context ctx, String key, boolean val) {
        putInt(ctx, key, val ? 1 : 0);
    }

    public static String getString(Context ctx, String key, String def) {
        try {
            String v = Settings.Secure.getString(ctx.getContentResolver(), key);
            if (v != null && !v.isEmpty()) return v;
        } catch (SecurityException ignored) {
        }
        return prefs(ctx).getString(key, def);
    }

    public static void putString(Context ctx, String key, String val) {
        prefs(ctx).edit().putString(key, val).apply();
        try {
            Settings.Secure.putString(ctx.getContentResolver(), key, val);
        } catch (SecurityException ignored) {
        }
    }

    public static int getBarMode(Context ctx) {
        int m = getInt(ctx, KEY_DESKTOP_MODE, -1);
        if (m >= 0 && m <= 2) return m;
        boolean single = getBool(ctx, KEY_SINGLE_BAR, false);
        boolean dock = getBool(ctx, KEY_BAR_DOCK, false);
        boolean classic = getBool(ctx, KEY_CLASSIC_BAR, false);
        if (dock || (single && classic)) return MODE_DOCK;
        if (single) return MODE_SINGLE_BAR;
        return MODE_STANDARD;
    }

    public static void setBarMode(Context ctx, int mode) {
        int clamped = Math.max(0, Math.min(2, mode));
        putInt(ctx, KEY_DESKTOP_MODE, clamped);
        putBool(ctx, KEY_SINGLE_BAR, clamped == MODE_SINGLE_BAR);
        putBool(ctx, KEY_CLASSIC_BAR, false);
        putBool(ctx, KEY_BAR_DOCK, clamped == MODE_DOCK);
        notifyChanged(ctx);
    }

    public static int getLauncherStyle(Context ctx) {
        return Math.max(0, Math.min(2, getInt(ctx, KEY_LAUNCHER_STYLE, LAUNCHER_START)));
    }

    public static void setLauncherStyle(Context ctx, int style) {
        putInt(ctx, KEY_LAUNCHER_STYLE, Math.max(0, Math.min(2, style)));
        notifyChanged(ctx);
    }

    public static int getStartView(Context ctx) {
        return Math.max(0, Math.min(2, getInt(ctx, KEY_START_VIEW, VIEW_CATEGORY)));
    }

    public static void setStartView(Context ctx, int view) {
        putInt(ctx, KEY_START_VIEW, Math.max(0, Math.min(2, view)));
    }

    public static boolean isDock(Context ctx) {
        return getBarMode(ctx) == MODE_DOCK;
    }

    public static boolean isDockAutoHide(Context ctx) {
        return getBool(ctx, KEY_DOCK_AUTOHIDE, false);
    }

    public static boolean isLightTheme(Context ctx) {
        return getBool(ctx, KEY_THEME_LIGHT, false);
    }

    public static void setLightTheme(Context ctx, boolean light) {
        putBool(ctx, KEY_THEME_LIGHT, light);
        notifyChanged(ctx);
    }

    public static int getPalette(Context ctx) {
        return Math.max(0, Math.min(1, getInt(ctx, KEY_THEME_PALETTE, PALETTE_BLUE_IRIS)));
    }

    public static void setPalette(Context ctx, int palette) {
        int p = Math.max(0, Math.min(1, palette));
        putInt(ctx, KEY_THEME_PALETTE, p);
        putInt(ctx, KEY_WALLPAPER_IDX, p);
        notifyChanged(ctx);
    }

    public static int getWallpaperIndex(Context ctx) {
        return Math.max(0, Math.min(1, getInt(ctx, KEY_WALLPAPER_IDX, PALETTE_BLUE_IRIS)));
    }

    public static boolean isNightLight(Context ctx) {
        return getBool(ctx, KEY_NIGHT_LIGHT, false);
    }

    public static void setNightLight(Context ctx, boolean on) {
        putBool(ctx, KEY_NIGHT_LIGHT, on);
        notifyChanged(ctx);
    }

    public static boolean isHideWidgets(Context ctx) {
        return getBool(ctx, KEY_HIDE_WIDGETS, false);
    }

    public static boolean isHideShortcuts(Context ctx) {
        return getBool(ctx, KEY_HIDE_SHORTCUTS, false);
    }

    public static float getTaskbarScale(Context ctx) {
        int lvl = getInt(ctx, KEY_TASKBAR_SIZE, 0);
        if (lvl == 1) return 1.15f;
        if (lvl == 2) return 1.3f;
        return 1.0f;
    }

    public static boolean isGlassEnabled(Context ctx) {
        return getBool(ctx, KEY_BAR_GLASS, !isSoftpipe());
    }

    public static boolean isSoftpipe() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            String v = (String) sp.getMethod("get", String.class, String.class)
                    .invoke(null, "ro.boot.softpipe", "0");
            return "1".equals(v);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static List<String> getQsTilesOrder(Context ctx) {
        String raw = getString(ctx, KEY_QS_TILES_ORDER, "");
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>(Arrays.asList(DEFAULT_TILES));
        }
        List<String> out = new ArrayList<>();
        if (!"__none__".equals(raw)) {
            for (String s : raw.split(",")) {
                String t = s.trim();
                if (!t.isEmpty() && !out.contains(t)) out.add(t);
            }
        }
        return out;
    }

    public static void setQsTilesOrder(Context ctx, List<String> order) {
        if (order.isEmpty()) {
            putString(ctx, KEY_QS_TILES_ORDER, "__none__");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < order.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(order.get(i));
            }
            putString(ctx, KEY_QS_TILES_ORDER, sb.toString());
        }
        notifyChanged(ctx);
    }

    public static void toggleTileActive(Context ctx, String id) {
        List<String> cur = getQsTilesOrder(ctx);
        if (cur.contains(id)) cur.remove(id);
        else cur.add(id);
        setQsTilesOrder(ctx, cur);
    }

    public static void resetQsTiles(Context ctx) {
        setQsTilesOrder(ctx, Arrays.asList(DEFAULT_TILES));
    }

    public static Set<String> getWideTiles(Context ctx) {
        return new LinkedHashSet<>(Arrays.asList(DEFAULT_WIDE_TILES));
    }

    public static void toggleTileWide(Context ctx, String tileId) {
        // Wi-Fi and Bluetooth remain wide tiles matching the Golden Gate layout.
    }

    public static List<String> getPinnedApps(Context ctx) {
        String raw = prefs(ctx).getString(KEY_PINNED_APPS, "");
        if (raw == null || raw.isEmpty()) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    public static boolean togglePinnedApp(Context ctx, String pkg) {
        List<String> pinned = getPinnedApps(ctx);
        boolean added;
        if (pinned.contains(pkg)) {
            pinned.remove(pkg);
            added = false;
        } else {
            pinned.add(pkg);
            added = true;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pinned.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(pinned.get(i));
        }
        prefs(ctx).edit().putString(KEY_PINNED_APPS, sb.toString()).apply();
        notifyChanged(ctx);
        return Collections.unmodifiableList(pinned).contains(pkg) && added;
    }

    public static void notifyChanged(Context ctx) {
        Intent i = new Intent(ACTION_CONFIG_CHANGED);
        i.setPackage(ctx.getPackageName());
        ctx.sendBroadcast(i);
    }
}
