package org.a18pc.shell;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Exact clone of Golden Gate Android 18 Settings (#wSettings):
 * - Main view: 6 grouped Material You .line cards (Desktop & taskbar, Quick Settings,
 *   Connected devices, Wallpaper & style, Dark theme, About desktop)
 * - Desktop & taskbar view: 3 Desktop mode preview cards, 3 App launcher preview cards,
 *   Auto-hide Dock switch (in Dock mode), Preview launcher pill button
 * - Wallpaper & style view: Blue iris & Golden Gate wallpaper swatches (sets real wallpaper!),
 *   Hide widgets, Hide shortcuts, Night Light
 */
public final class DesktopSettingsActivity extends Activity {
    private String page = "main";
    private PcTheme theme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String p = getIntent() != null ? getIntent().getStringExtra("page") : null;
        if (p != null) page = p;
        render();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String p = intent != null ? intent.getStringExtra("page") : null;
        if (p != null) page = p;
        render();
    }

    private void render() {
        theme = PcTheme.of(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(theme.low);
        sv.setFillViewport(true);
        FrameLayout centerWrap = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = PcTheme.dp(this, 22);
        boolean stockMode = PcConfig.isStockMode(this);
        int topPad = PcTheme.dp(this, stockMode ? 18 : 46);
        int botPad = PcTheme.dp(this, stockMode ? 28 : 88);
        root.setPadding(pad, topPad, pad, botPad);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxW = Math.min(screenW, PcTheme.dp(this, 760));
        centerWrap.addView(root, new FrameLayout.LayoutParams(
                maxW, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        sv.addView(centerWrap);
        setContentView(sv);

        if ("desktop".equals(page)) renderDesktop(root);
        else if ("wallpaper".equals(page)) renderWallpaper(root);
        else renderMain(root);
    }

    private void renderMain(LinearLayout root) {
        TextView title = txt("Settings", 24, theme.ink, 500);
        root.addView(title, lm(0, 0, 0, 10));

        // Live ISO vs Installed Disk status banner
        TextView banner = txt(readBootModeBanner(), 11.5f, theme.accent, 600);
        banner.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 8), PcTheme.dp(this, 14), PcTheme.dp(this, 8));
        banner.setBackground(PcTheme.roundedRect(PcTheme.mix(theme.accent, theme.surface, theme.dark ? 0.22f : 0.14f),
                PcTheme.dp(this, 16), PcTheme.withAlpha(theme.accent, 0x55), PcTheme.dp(this, 1)));
        root.addView(banner, lm(0, 0, 0, 14));

        int curMode = PcConfig.getBarMode(this);
        int curLaunch = PcConfig.getLauncherStyle(this);
        String modeSub = PcConfig.DESKTOP_MODE_NAMES[curMode] + " · " + PcConfig.LAUNCHER_STYLE_NAMES[curLaunch];

        boolean stock = PcConfig.isStockMode(this);
        int totalRows = 15;
        root.addView(groupItem(0, totalRows, PcIconDrawable.RESIZE, "OS Mode",
                (stock ? "Stock Mode (Google Pixel OS)" : "Customized Mode (VeeraOS)") + " · Switch any time", () -> {
                    Intent mi = new Intent(this, ModeChooserActivity.class);
                    mi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(mi);
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(1, totalRows, PcIconDrawable.MONITOR, "Desktop & taskbar", modeSub, () -> {
            page = "desktop"; render();
        }), lm(0, 0, 0, 3));
        root.addView(groupItem(2, totalRows, PcIconDrawable.SOUND_SLIDERS, "Quick Settings", "Wi-Fi, Bluetooth, sound and display", () -> {
            startShellAction(PcOverlayService.ACTION_TOGGLE_CONTROL_CENTER);
        }), lm(0, 0, 0, 3));
        root.addView(groupItem(3, totalRows, PcIconDrawable.BLUETOOTH, "Connected devices", "Bluetooth and casting", () -> {
            PcOverlayService.launchFreeform(this, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        }), lm(0, 0, 0, 3));
        root.addView(groupItem(4, totalRows, PcIconDrawable.WALLPAPER, "Wallpaper & style", "Wallpapers, colors and widgets", () -> {
            page = "wallpaper"; render();
        }), lm(0, 0, 0, 3));
        root.addView(groupSwitchItem(5, totalRows, PcIconDrawable.DARK_MODE, "Dark theme",
                !PcConfig.isLightTheme(this), (b, v) -> {
                    PcConfig.setLightTheme(this, !v);
                    startShellAction(PcOverlayService.ACTION_REBUILD);
                    render();
                }), lm(0, 0, 0, 3));
        root.addView(groupSwitchItem(6, totalRows, PcIconDrawable.ASSIST, "Cursor shake to Gemini",
                PcConfig.getBool(this, PcConfig.KEY_GEMINI_SHAKE, true), (b, v) -> {
                    PcConfig.putBool(this, PcConfig.KEY_GEMINI_SHAKE, v);
                    Toast.makeText(this, v ? "Cursor shake to Gemini enabled" : "Cursor shake disabled", Toast.LENGTH_SHORT).show();
                }), lm(0, 0, 0, 3));
        final String[] sensLabels = {"Low", "Medium", "High"};
        int curSens = PcConfig.getInt(this, PcConfig.KEY_GEMINI_SHAKE_SENSITIVITY, 1);
        if (curSens < 0 || curSens >= sensLabels.length) curSens = 1;
        final int sensIdx = curSens;
        root.addView(groupItem(7, totalRows, PcIconDrawable.SOUND_SLIDERS, "Shake sensitivity",
                sensLabels[sensIdx] + " · Tap to cycle Low / Medium / High", () -> {
                    int next = (sensIdx + 1) % sensLabels.length;
                    PcConfig.putInt(this, PcConfig.KEY_GEMINI_SHAKE_SENSITIVITY, next);
                    Toast.makeText(this, "Shake sensitivity: " + sensLabels[next], Toast.LENGTH_SHORT).show();
                    render();
                }), lm(0, 0, 0, 3));
        final String[] modeLabels = {"Floating card", "Android Assist"};
        int curShakeMode = PcConfig.getInt(this, PcConfig.KEY_GEMINI_SHAKE_MODE, 0);
        if (curShakeMode < 0 || curShakeMode >= modeLabels.length) curShakeMode = 0;
        final int shakeModeIdx = curShakeMode;
        root.addView(groupItem(8, totalRows, PcIconDrawable.ASSIST, "Shake action",
                modeLabels[shakeModeIdx] + " · Tap to switch mode", () -> {
                    int next = (shakeModeIdx + 1) % modeLabels.length;
                    PcConfig.putInt(this, PcConfig.KEY_GEMINI_SHAKE_MODE, next);
                    Toast.makeText(this, "Shake action: " + modeLabels[next], Toast.LENGTH_SHORT).show();
                    render();
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(9, totalRows, PcIconDrawable.KEYBOARD, "Keyboard shortcuts",
                "Super, Ctrl+Esc, Alt+Tab, Super+D & more", this::showShortcutsDialog), lm(0, 0, 0, 3));
        root.addView(groupItem(10, totalRows, PcIconDrawable.REFRESH, "Installer, Updates & Add-ons",
                "Install VeeraOS to disk, manage A/B slots & add-ons", () -> {
                    Intent ii = new Intent(this, InstallerActivity.class);
                    ii.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(ii);
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(11, totalRows, PcIconDrawable.FILE, "Logs, System Report & Feedback",
                "Collect diagnostics, inspect logs & report issues", () -> {
                    Intent ri = new Intent(this, InstallerActivity.class);
                    ri.putExtra("page", "logs");
                    ri.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(ri);
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(12, totalRows, PcIconDrawable.BELL, "VeeraOS Beta Notice",
                "Why Android 17 logos may appear in Android 18 Beta 2", () -> {
                    Intent bi = new Intent(this, BetaNoticeActivity.class);
                    bi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(bi);
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(13, totalRows, PcIconDrawable.TRASH, "Reset desktop layout",
                "Restore default icons, widget position & Standard bar", () -> {
                    PcConfig.putString(this, PcConfig.KEY_DESKTOP_SHORTCUTS, null);
                    PcConfig.putInt(this, PcConfig.KEY_WIDGET_X, -1);
                    PcConfig.putInt(this, PcConfig.KEY_WIDGET_Y, -1);
                    PcConfig.setBarMode(this, PcConfig.MODE_STANDARD);
                    startShellAction(PcOverlayService.ACTION_REBUILD);
                    Toast.makeText(this, "Desktop layout reset to defaults", Toast.LENGTH_SHORT).show();
                }), lm(0, 0, 0, 3));
        root.addView(groupItem(14, totalRows, PcIconDrawable.SETTINGS, "About desktop",
                android.os.Build.MODEL + " · " + android.os.Build.DISPLAY, () -> {
                    PcOverlayService.launchFreeform(this, new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
                }), lm(0, 0, 0, 14));

        // Quick actions row
        TextView openSys = new TextView(this);
        openSys.setText("Open full Android Settings");
        openSys.setTextSize(13);
        openSys.setTypeface(PcTheme.font(this, 500));
        openSys.setTextColor(theme.accent);
        openSys.setPadding(PcTheme.dp(this, 6), PcTheme.dp(this, 8), 0, 0);
        openSys.setOnClickListener(v -> PcOverlayService.launchFreeform(this, new Intent(Settings.ACTION_SETTINGS)));
        root.addView(openSys);
    }

    private void renderDesktop(LinearLayout root) {
        addSubHeader(root, "Desktop & taskbar");

        // Desktop mode (3 preview cards)
        root.addView(txt("Desktop mode", 13.5f, theme.dim, 500), lm(2, 4, 0, 10));
        LinearLayout mRow = new LinearLayout(this);
        mRow.setOrientation(LinearLayout.HORIZONTAL);
        int curMode = PcConfig.getBarMode(this);
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            LinearLayout card = previewCard(BarPreviewView.KIND_MODE, mode,
                    PcConfig.DESKTOP_MODE_NAMES[mode], mode == curMode, () -> {
                        PcConfig.setBarMode(this, mode);
                        startShellAction(PcOverlayService.ACTION_REBUILD);
                        render();
                    });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.leftMargin = PcTheme.dp(this, 10);
            mRow.addView(card, clp);
        }
        root.addView(mRow, lm(0, 0, 0, 18));

        // App launcher (3 preview cards)
        root.addView(txt("App launcher", 13.5f, theme.dim, 500), lm(2, 0, 0, 10));
        LinearLayout lRow = new LinearLayout(this);
        lRow.setOrientation(LinearLayout.HORIZONTAL);
        int curLaunch = PcConfig.getLauncherStyle(this);
        for (int i = 0; i < 3; i++) {
            final int style = i;
            LinearLayout card = previewCard(BarPreviewView.KIND_LAUNCHER, style,
                    PcConfig.LAUNCHER_STYLE_NAMES[style], style == curLaunch, () -> {
                        PcConfig.setLauncherStyle(this, style);
                        startShellAction(PcOverlayService.ACTION_REBUILD);
                        render();
                    });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.leftMargin = PcTheme.dp(this, 10);
            lRow.addView(card, clp);
        }
        root.addView(lRow, lm(0, 0, 0, 16));

        // Auto-hide Dock toggle (visible in Dock mode)
        if (curMode == PcConfig.MODE_DOCK) {
            LinearLayout auto = new LinearLayout(this);
            auto.setOrientation(LinearLayout.HORIZONTAL);
            auto.setGravity(Gravity.CENTER_VERTICAL);
            auto.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 12), PcTheme.dp(this, 14), PcTheme.dp(this, 12));
            auto.setBackground(PcTheme.roundedRect(theme.bg, PcTheme.dp(this, 18)));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(new PcIconDrawable(PcIconDrawable.MONITOR, theme.ink));
            auto.addView(iv, new LinearLayout.LayoutParams(PcTheme.dp(this, 20), PcTheme.dp(this, 20)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(txt("Auto-hide Dock", 14, theme.ink, 500));
            col.addView(txt("Move to or tap the bottom edge to reveal it", 12, theme.dim, 400));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = PcTheme.dp(this, 12);
            auto.addView(col, clp);
            Switch sw = new Switch(this);
            sw.setChecked(PcConfig.isDockAutoHide(this));
            sw.setOnCheckedChangeListener((b, v) -> {
                PcConfig.putBool(this, PcConfig.KEY_DOCK_AUTOHIDE, v);
                startShellAction(PcOverlayService.ACTION_REBUILD);
            });
            auto.addView(sw);
            root.addView(auto, lm(0, 0, 0, 16));
        }

        // Centered "Preview launcher" pill button
        LinearLayout btnWrap = new LinearLayout(this);
        btnWrap.setGravity(Gravity.CENTER);
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(PcTheme.dp(this, 20), PcTheme.dp(this, 11), PcTheme.dp(this, 22), PcTheme.dp(this, 11));
        btn.setBackground(PcTheme.roundedRect(theme.accent, PcTheme.dp(this, 28)));
        ImageView giv = new ImageView(this);
        giv.setImageDrawable(new PcIconDrawable(PcIconDrawable.VIEW_GRID, theme.onAccent));
        btn.addView(giv, new LinearLayout.LayoutParams(PcTheme.dp(this, 18), PcTheme.dp(this, 18)));
        TextView bt = txt("Preview launcher", 14, theme.onAccent, 500);
        LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btlp.leftMargin = PcTheme.dp(this, 8);
        btn.addView(bt, btlp);
        btn.setOnClickListener(v -> startShellAction(PcOverlayService.ACTION_TOGGLE_START));
        btnWrap.addView(btn);
        root.addView(btnWrap, lm(0, 4, 0, 0));
    }

    private void renderWallpaper(LinearLayout root) {
        addSubHeader(root, "Wallpaper & style");

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int cur = PcConfig.getWallpaperIndex(this);
        String[] names = {"Blue iris", "Veera Rose"};
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            int p = PcTheme.dp(this, 5);
            card.setPadding(p, p, p, PcTheme.dp(this, 10));
            card.setBackground(PcTheme.roundedRect(theme.bg, PcTheme.dp(this, 18),
                    cur == idx ? theme.accent : Color.TRANSPARENT, PcTheme.dp(this, 2)));

            FrameLayout imgWrap = new FrameLayout(this);
            ImageView iv = new ImageView(this);
            Bitmap bmp = PcTheme.wallpaper(this, idx);
            if (bmp != null) iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imgWrap.addView(iv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 130)));
            card.addView(imgWrap, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 130)));
            card.addView(txt(names[i], 13.5f, cur == idx ? theme.accent : theme.ink, 500), lm(0, 8, 0, 0));
            card.setOnClickListener(v -> {
                PcConfig.setPalette(this, idx);
                boolean ok = PcTheme.applySystemWallpaper(this, idx);
                startShellAction(PcOverlayService.ACTION_REBUILD);
                Toast.makeText(this, names[idx] + (ok ? " applied" : " theme applied"), Toast.LENGTH_SHORT).show();
                render();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i == 1) clp.leftMargin = PcTheme.dp(this, 12);
            row.addView(card, clp);
        }
        root.addView(row, lm(0, 4, 0, 16));

        root.addView(groupSwitchItem(0, 4, PcIconDrawable.DARK_MODE, "Dark theme",
                !PcConfig.isLightTheme(this), (b, v) -> {
                    PcConfig.setLightTheme(this, !v);
                    startShellAction(PcOverlayService.ACTION_REBUILD);
                    render();
                }), lm(0, 0, 0, 3));
        if (SystemState.hasNightLight(this)) root.addView(groupSwitchItem(1, 4, PcIconDrawable.NIGHT_LIGHT, "Night Light",
                PcConfig.isNightLight(this), (b, v) -> {
                    PcConfig.setNightLight(this, v);
                    startShellAction(PcOverlayService.ACTION_REBUILD);
                }), lm(0, 0, 0, 3));
        root.addView(groupSwitchItem(2, 4, PcIconDrawable.CLOCK, "Hide widgets",
                PcConfig.isHideWidgets(this), (b, v) -> {
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_WIDGETS, v);
                    PcConfig.notifyChanged(this);
                }), lm(0, 0, 0, 3));
        root.addView(groupSwitchItem(3, 4, PcIconDrawable.VIEW_GRID, "Hide shortcuts",
                PcConfig.isHideShortcuts(this), (b, v) -> {
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_SHORTCUTS, v);
                    PcConfig.notifyChanged(this);
                }), lm(0, 0, 0, 8));
    }

    private LinearLayout previewCard(int kind, int idx, String label, boolean selected, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = PcTheme.dp(this, 5);
        card.setPadding(p, p, p, PcTheme.dp(this, 8));
        card.setBackground(PcTheme.roundedRect(selected ? PcTheme.mix(theme.bg, theme.accent, 0.86f) : theme.bg,
                PcTheme.dp(this, 14),
                selected ? theme.accent : Color.TRANSPARENT, PcTheme.dp(this, 2)));
        BarPreviewView pv = new BarPreviewView(this, kind, idx);
        pv.setSelectedMode(selected);
        card.addView(pv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView tv = txt(label, 12.5f, selected ? theme.accent : theme.ink, selected ? 600 : 500);
        tv.setGravity(Gravity.CENTER);
        card.addView(tv, lm(0, 7, 0, 0));
        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    private void addSubHeader(LinearLayout root, String titleText) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout back = new FrameLayout(this);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new PcIconDrawable(PcIconDrawable.ARROW_BACK, theme.ink));
        back.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(this, 22), PcTheme.dp(this, 22), Gravity.CENTER));
        back.setOnClickListener(v -> { page = "main"; render(); });
        h.addView(back, new LinearLayout.LayoutParams(PcTheme.dp(this, 36), PcTheme.dp(this, 36)));
        TextView tv = txt(titleText, 21, theme.ink, 500);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = PcTheme.dp(this, 8);
        h.addView(tv, tlp);
        root.addView(h, lm(0, 0, 0, 14));
    }

    private LinearLayout groupItem(int idx, int total, int icon, String title, String sub, Runnable onClick) {
        LinearLayout r = groupBase(idx, total, icon, title, sub);
        ImageView ch = new ImageView(this);
        ch.setImageDrawable(new PcIconDrawable(PcIconDrawable.CHEVRON_RIGHT, theme.dim));
        r.addView(ch, new LinearLayout.LayoutParams(PcTheme.dp(this, 18), PcTheme.dp(this, 18)));
        r.setOnClickListener(v -> onClick.run());
        return r;
    }

    private LinearLayout groupSwitchItem(int idx, int total, int icon, String title, boolean checked,
                                         android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout r = groupBase(idx, total, icon, title, null);
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        r.addView(sw);
        return r;
    }

    private LinearLayout groupBase(int idx, int total, int icon, String title, String sub) {
        float big = PcTheme.dp(this, 19);
        float sm = PcTheme.dp(this, 7);
        float top = idx == 0 ? big : sm;
        float bot = idx == total - 1 ? big : sm;

        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(PcTheme.dp(this, 54));
        r.setPadding(PcTheme.dp(this, 16), PcTheme.dp(this, 10), PcTheme.dp(this, 14), PcTheme.dp(this, 10));
        r.setBackground(PcTheme.asymmetricRect(theme.bg, top, top, bot, bot));

        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new PcIconDrawable(icon, theme.ink));
        r.addView(iv, new LinearLayout.LayoutParams(PcTheme.dp(this, 21), PcTheme.dp(this, 21)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(txt(title, 14.5f, theme.ink, 500));
        if (sub != null) col.addView(txt(sub, 12, theme.dim, 400));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = PcTheme.dp(this, 14);
        r.addView(col, clp);
        return r;
    }

    private TextView txt(String s, float sp, int color, int weight) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(PcTheme.font(this, weight));
        return tv;
    }

    private LinearLayout.LayoutParams lm(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(PcTheme.dp(this, l), PcTheme.dp(this, t), PcTheme.dp(this, r), PcTheme.dp(this, b));
        return lp;
    }

    private String readBootModeBanner() {
        String slot = "live";
        boolean persist = false;
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader("/data/.a18pc_boot"))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("ACTIVE_SLOT=")) slot = line.substring(12).trim();
                else if (line.startsWith("DATA_PERSISTENT=")) persist = "1".equals(line.substring(16).trim());
            }
        } catch (Throwable ignored) {}
        if ("live".equals(slot)) {
            return "LIVE ISO MODE · Temporary storage — use OS Installer to save VeeraOS to disk";
        }
        return "INSTALLED DISK · Active Slot " + slot.toUpperCase()
                + (persist ? " · Persistent ext4 storage" : " · Temporary storage");
    }

    private void showShortcutsDialog() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("VeeraOS Keyboard Shortcuts")
                .setMessage(
                        "• Super / Win (tap)  —  Open App Launcher\n"
                        + "• Ctrl + Esc  —  Open App Launcher\n"
                        + "• Alt + Tab  —  Switch windows (Recents)\n"
                        + "• Super + D  —  Show Desktop\n"
                        + "• Super + A  —  Toggle Control Center\n"
                        + "• Super + N  —  Toggle Notifications\n"
                        + "• Super / Ctrl + Space  —  Universal Search\n"
                        + "• Super + L  —  Lock screen\n"
                        + "• Super + I  —  Desktop Settings\n"
                        + "• Shake cursor L↔R  —  Launch Gemini Assistant")
                .setPositiveButton("Close", null)
                .show();
    }

    private void startShellAction(String action) {
        try {
            Intent i = new Intent(this, PcOverlayService.class);
            i.setAction(action);
            startForegroundService(i);
        } catch (Throwable ignored) {}
    }
}
