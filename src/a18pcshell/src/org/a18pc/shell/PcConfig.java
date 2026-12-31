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
    public static final String KEY_QS_TILES_ORDER = "capiva_qs_tiles_v1";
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

    // Exact CapivaOS Android 17 Quick Settings layout (04-quick-settings.png):
    // 2x2 wide pills: Wi-Fi, Bluetooth, Cast, Modes (DND)
    // 4-col small grid: Airplane, Auto-rotate, Battery Saver, Clock, Home (controls), Screen record
    // Balanced 8-tile Control Center grid (2 full 4-column rows — guaranteed visible on PC)
    public static final String[] DEFAULT_TILES = new String[] {
            "airplane", "rotate", "saver", "clock",
            "home", "record", "dark", "audio"
    };
    public static final String KEY_GEMINI_SHAKE = "veeraos_gemini_shake";
    public static final String KEY_GEMINI_SHAKE_SENSITIVITY = "veeraos_gemini_shake_sens"; // 0=Low, 1=Medium, 2=High
    public static final String KEY_GEMINI_SHAKE_MODE = "veeraos_gemini_shake_mode";        // 0=Floating, 1=Android Assist
    public static final String[] ALL_OPTIONAL_TILES = new String[] {
            "airplane", "rotate", "saver", "clock",
            "home", "record", "dark", "night",
            "hotspot", "mic", "video", "calc",
            "note", "calendar", "audio", "style"
    };

    public static final String[] DEFAULT_WIDE_TILES = new String[] {
            "wifi", "bluetooth", "cast", "dnd"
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

    public static final String KEY_OS_MODE = "a18pc_os_mode";
    public static final String KEY_NAV_MODE = "navigation_mode";

    public static boolean isStockMode(Context ctx) {
        try {
            String m = Settings.Global.getString(ctx.getContentResolver(), KEY_OS_MODE);
            if ("stock".equals(m)) return true;
            if ("custom".equals(m)) return false;
        } catch (SecurityException ignored) {}
        return !getBool(ctx, KEY_OVERLAY_BARS_ENABLED, true);
    }

    public static int getNavMode(Context ctx) {
        try {
            return Settings.Secure.getInt(ctx.getContentResolver(), KEY_NAV_MODE, 2) == 0 ? 0 : 2;
        } catch (SecurityException ignored) {
            return 2;
        }
    }

    public static boolean requestOsMode(Context ctx, boolean stock, int navMode) {
        int nav = (navMode == 0) ? 0 : 2;
        String mode = stock ? "stock" : "custom";
        prefs(ctx).edit().putInt(KEY_OVERLAY_BARS_ENABLED, stock ? 0 : 1).apply();
        try {
            java.io.File req = new java.io.File(ctx.getFilesDir(), "mode_req");
            java.io.FileOutputStream out = new java.io.FileOutputStream(req);
            out.write((mode + "\n" + nav + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.close();
            return true;
        } catch (java.io.IOException e) {
            return false;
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
        return (ctx.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static void setLightTheme(Context ctx, boolean light) {
        android.app.UiModeManager ui = ctx.getSystemService(android.app.UiModeManager.class);
        int mode = light ? android.app.UiModeManager.MODE_NIGHT_NO : android.app.UiModeManager.MODE_NIGHT_YES;
        try {
            ui.setNightMode(mode);
            if (ui.getNightMode() == mode) { notifyChanged(ctx); return; }
        } catch (SecurityException denied) { /* Android manages this setting. */ }
        SystemState.settings(ctx, "android.settings.DARK_THEME_SETTINGS");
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
        return Settings.Secure.getInt(ctx.getContentResolver(), "night_display_activated", 0) == 1;
    }

    public static void setNightLight(Context ctx, boolean on) {
        if (SystemState.hasNightLight(ctx)) {
            try {
                if (Settings.Secure.putInt(ctx.getContentResolver(), "night_display_activated", on ? 1 : 0)) return;
            } catch (SecurityException denied) { /* Use Settings below. */ }
            SystemState.settings(ctx, "android.settings.NIGHT_DISPLAY_SETTINGS");
        } else SystemState.settings(ctx, Settings.ACTION_DISPLAY_SETTINGS);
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

    private static final boolean SOFTPIPE = detectSoftpipe();

    public static boolean isSoftpipe() { return SOFTPIPE; }

    private static boolean detectSoftpipe() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            String v = (String) sp.getMethod("get", String.class, String.class)
                    .invoke(null, "ro.boot.softpipe", "0");
            return "1".equals(v);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader("/proc/cmdline"))) {
                return (" " + in.readLine() + " ").contains(" androidboot.softpipe=1 ");
            } catch (java.io.IOException | SecurityException unavailable) {
                return false;
            }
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
        // The open tile editor refreshes itself; a global rebuild would dismiss it.
    }

    public static void toggleTileActive(Context ctx, String id) {
        List<String> cur = getQsTilesOrder(ctx);
        if (cur.contains(id)) cur.remove(id);
        else cur.add(id);
        setQsTilesOrder(ctx, cur);
    }

    public static void moveTileActive(Context ctx, String id, int delta) {
        List<String> cur = getQsTilesOrder(ctx);
        int from = cur.indexOf(id);
        if (from < 0) return;
        int to = Math.max(0, Math.min(cur.size() - 1, from + delta));
        if (from == to) return;
        cur.remove(from);
        cur.add(to, id);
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

    public static final String KEY_DESKTOP_SHORTCUTS = "gg_desktop_shortcuts";
    public static final String KEY_WIDGET_X = "gg_widget_x_dp";
    public static final String KEY_WIDGET_Y = "gg_widget_y_dp";

    public static final String[] DEFAULT_PINS = {
            "com.google.android.apps.bard",
            "com.google.android.documentsui",
            "com.android.chrome",
            "com.google.android.gm",
            "com.google.android.apps.photos",
            "com.google.android.youtube",
            "com.google.android.apps.messaging",
            "com.android.vending",
            "com.google.android.deskclock",
            "com.android.settings"
    };

    public static final class DesktopShortcut {
        public final String pkg;
        public float xDp;
        public float yDp;
        public DesktopShortcut(String pkg, float xDp, float yDp) {
            this.pkg = pkg; this.xDp = xDp; this.yDp = yDp;
        }
    }

    public static List<String> getPinnedApps(Context ctx) {
        String raw = prefs(ctx).getString(KEY_PINNED_APPS, null);
        if (raw == null) {
            List<String> out = new ArrayList<>();
            for (String p : DEFAULT_PINS) {
                if (ctx.getPackageManager().getLaunchIntentForPackage(p) != null) out.add(p);
            }
            return out;
        }
        if ("__none__".equals(raw) || raw.isEmpty()) return new ArrayList<>();
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    public static void setPinnedApps(Context ctx, List<String> pinned) {
        if (pinned.isEmpty()) {
            prefs(ctx).edit().putString(KEY_PINNED_APPS, "__none__").apply();
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < pinned.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(pinned.get(i));
            }
            prefs(ctx).edit().putString(KEY_PINNED_APPS, sb.toString()).apply();
        }
        notifyChanged(ctx);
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
        setPinnedApps(ctx, pinned);
        return added;
    }

    public static void movePinnedApp(Context ctx, String pkg, int targetIndex) {
        List<String> pinned = getPinnedApps(ctx);
        int from = pinned.indexOf(pkg);
        if (from < 0) return;
        int to = Math.max(0, Math.min(pinned.size() - 1, targetIndex));
        if (from == to) return;
        pinned.remove(from);
        pinned.add(to, pkg);
        setPinnedApps(ctx, pinned);
    }

    public static float getWidgetX(Context ctx) {
        return prefs(ctx).getFloat(KEY_WIDGET_X, 58f);
    }

    public static float getWidgetY(Context ctx) {
        return prefs(ctx).getFloat(KEY_WIDGET_Y, 78f);
    }

    public static void setWidgetPos(Context ctx, float xDp, float yDp) {
        prefs(ctx).edit().putFloat(KEY_WIDGET_X, xDp).putFloat(KEY_WIDGET_Y, yDp).apply();
    }

    public static void resetWidgetPos(Context ctx) {
        setWidgetPos(ctx, 58f, 78f);
    }

    public static List<DesktopShortcut> getDesktopShortcuts(Context ctx) {
        String raw = prefs(ctx).getString(KEY_DESKTOP_SHORTCUTS, null);
        if (raw == null) {
            List<DesktopShortcut> defaults = new ArrayList<>();
            String[][] groups = {
                    {"com.google.android.apps.docs", "com.google.android.documentsui", "com.android.documentsui"},
                    {"com.google.android.keep", "com.google.android.deskclock", "com.android.deskclock"},
                    {"com.google.android.calendar", "com.android.calendar", "com.android.settings"}
            };
            float x = 44f;
            for (String[] g : groups) {
                for (String pkg : g) {
                    if (ctx.getPackageManager().getLaunchIntentForPackage(pkg) != null) {
                        defaults.add(new DesktopShortcut(pkg, x, 248f));
                        x += 96f;
                        break;
                    }
                }
            }
            return defaults;
        }
        if ("__none__".equals(raw) || raw.isEmpty()) return new ArrayList<>();
        List<DesktopShortcut> out = new ArrayList<>();
        for (String entry : raw.split(";")) {
            String[] parts = entry.split(":");
            if (parts.length == 3 && !parts[0].trim().isEmpty()) {
                try {
                    out.add(new DesktopShortcut(parts[0].trim(),
                            Float.parseFloat(parts[1]), Float.parseFloat(parts[2])));
                } catch (NumberFormatException ignored) {}
            }
        }
        return out;
    }

    public static void setDesktopShortcuts(Context ctx, List<DesktopShortcut> items) {
        if (items.isEmpty()) {
            prefs(ctx).edit().putString(KEY_DESKTOP_SHORTCUTS, "__none__").apply();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            DesktopShortcut sc = items.get(i);
            if (i > 0) sb.append(';');
            sb.append(sc.pkg).append(':').append(Math.round(sc.xDp)).append(':').append(Math.round(sc.yDp));
        }
        prefs(ctx).edit().putString(KEY_DESKTOP_SHORTCUTS, sb.toString()).apply();
    }

    public static boolean addDesktopShortcut(Context ctx, String pkg) {
        List<DesktopShortcut> list = getDesktopShortcuts(ctx);
        for (DesktopShortcut sc : list) {
            if (sc.pkg.equals(pkg)) return false;
        }
        int col = list.size() % 8;
        int row = list.size() / 8;
        list.add(new DesktopShortcut(pkg, 44f + col * 96f, 248f + row * 102f));
        setDesktopShortcuts(ctx, list);
        notifyChanged(ctx);
        return true;
    }

    public static void removeDesktopShortcut(Context ctx, String pkg) {
        List<DesktopShortcut> list = getDesktopShortcuts(ctx);
        list.removeIf(sc -> sc.pkg.equals(pkg));
        setDesktopShortcuts(ctx, list);
        notifyChanged(ctx);
    }

    public static void updateDesktopShortcutPos(Context ctx, String pkg, float xDp, float yDp) {
        List<DesktopShortcut> list = getDesktopShortcuts(ctx);
        for (DesktopShortcut sc : list) {
            if (sc.pkg.equals(pkg)) { sc.xDp = xDp; sc.yDp = yDp; break; }
        }
        setDesktopShortcuts(ctx, list);
    }

    public static void notifyChanged(Context ctx) {
        Intent i = new Intent(ACTION_CONFIG_CHANGED);
        i.setPackage(ctx.getPackageName());
        ctx.sendBroadcast(i);
    }
}
