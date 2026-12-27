package org.a18pc.shell;

import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Exact clone of Golden Gate Android 18 Quick Settings (#qs):
 * - 346dp wide, 33dp radius, var(--bg), 15dp padding
 * - Header: Edit tiles, Settings, Power chevron popup
 * - Sliders: Brightness + Night Light circle button, Volume + Sound settings circle button
 * - 2 wide tiles (Wi-Fi / Home Wi-Fi, Bluetooth / Pixel Buds) split icon + label
 * - 12 square/pill tiles (4 cols, 52dp row height, 30dp inactive pill / 16dp active rounded square)
 * - Sub-pages: Edit tiles (toggle active + Reset to default), Sound, Wi-Fi, Bluetooth
 */
public final class ControlCenterView extends LinearLayout {
    public interface Host {
        void closePopups();
        void refreshAll();
        void requestPowerAction(String action);
    }

    private final Host host;
    private PcTheme theme;
    private final LinearLayout mainSection;
    private final LinearLayout detailSection;

    public ControlCenterView(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        this.theme = PcTheme.of(ctx);

        setOrientation(VERTICAL);
        int pad = PcTheme.dp(ctx, 15);
        setPadding(pad, pad, pad, pad);
        setBackground(PcTheme.roundedRect(theme.bg, PcTheme.dp(ctx, 33), theme.stroke, PcTheme.dp(ctx, 1)));
        setElevation(PcConfig.isSoftpipe() ? 0 : PcTheme.dp(ctx, 14));

        mainSection = new LinearLayout(ctx);
        mainSection.setOrientation(VERTICAL);
        detailSection = new LinearLayout(ctx);
        detailSection.setOrientation(VERTICAL);
        detailSection.setVisibility(GONE);

        addView(mainSection, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(detailSection, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        renderMain();
    }

    private void renderMain() {
        Context ctx = getContext();
        theme = PcTheme.of(ctx);
        setBackground(PcTheme.roundedRect(theme.bg, PcTheme.dp(ctx, 33), theme.stroke, PcTheme.dp(ctx, 1)));
        mainSection.removeAllViews();
        mainSection.setVisibility(VISIBLE);
        detailSection.setVisibility(GONE);

        // Header actions (height 34dp)
        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        actions.addView(iconBtn(PcIconDrawable.EDIT_TILES, 36, () -> renderEditTiles()));
        View sp1 = new View(ctx);
        actions.addView(sp1, new LayoutParams(PcTheme.dp(ctx, 4), 1));
        actions.addView(iconBtn(PcIconDrawable.SETTINGS, 36, () -> {
            host.closePopups();
            PcOverlayService.launchFreeform(ctx, new Intent(ctx, DesktopSettingsActivity.class));
        }));
        actions.addView(new View(ctx), new LayoutParams(0, 1, 1f));

        // Power pill (60x36 with chevron)
        LinearLayout pwr = new LinearLayout(ctx);
        pwr.setOrientation(HORIZONTAL);
        pwr.setGravity(Gravity.CENTER);
        pwr.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 6));
        pwr.setBackground(PcTheme.roundedRect(PcTheme.withAlpha(theme.ink, 0x10), PcTheme.dp(ctx, 20)));
        ImageView piv = new ImageView(ctx);
        piv.setImageDrawable(new PcIconDrawable(PcIconDrawable.POWER, theme.ink));
        pwr.addView(piv, new LayoutParams(PcTheme.dp(ctx, 19), PcTheme.dp(ctx, 19)));
        ImageView ch = new ImageView(ctx);
        ch.setImageDrawable(new PcIconDrawable(PcIconDrawable.CHEVRON_DOWN, theme.ink));
        LayoutParams chlp = new LayoutParams(PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 14));
        chlp.leftMargin = PcTheme.dp(ctx, 4);
        pwr.addView(ch, chlp);
        pwr.setOnClickListener(v -> showPowerPopup(v));
        actions.addView(pwr);
        mainSection.addView(actions, lm(0, 0, 0, 10));

        // Sliders row (gap 8dp, bottom margin 16dp)
        // Row 1: Brightness + Night Light circle button
        LinearLayout bRow = new LinearLayout(ctx);
        bRow.setOrientation(HORIZONTAL);
        bRow.setGravity(Gravity.CENTER_VERTICAL);
        CapivaSliderView bSlider = new CapivaSliderView(ctx);
        bSlider.setStyle(theme.accent, theme.low, theme.dim, theme.onAccent, PcIconDrawable.SUN);
        int curBr = 184;
        try { curBr = Settings.System.getInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS); }
        catch (Throwable ignored) {}
        bSlider.setValue(Math.max(0.05f, curBr / 255f));
        bSlider.setListener((f, fromUser) -> {
            if (!fromUser) return;
            try {
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(ctx.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS, Math.max(5, Math.round(f * 255f)));
            } catch (Throwable ignored) {}
        });
        bRow.addView(bSlider, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        boolean nlOn = PcConfig.isNightLight(ctx);
        FrameLayout nlBtn = circleBtn(PcIconDrawable.NIGHT_LIGHT, nlOn, () -> {
            PcConfig.setNightLight(ctx, !PcConfig.isNightLight(ctx));
            host.refreshAll();
            renderMain();
        });
        LayoutParams nlp = new LayoutParams(PcTheme.dp(ctx, 34), PcTheme.dp(ctx, 34));
        nlp.leftMargin = PcTheme.dp(ctx, 8);
        bRow.addView(nlBtn, nlp);
        mainSection.addView(bRow, lm(0, 0, 0, 8));

        // Row 2: Volume + Sound settings circle button
        LinearLayout vRow = new LinearLayout(ctx);
        vRow.setOrientation(HORIZONTAL);
        vRow.setGravity(Gravity.CENTER_VERTICAL);
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        int maxV = am != null ? Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) : 15;
        int curV = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 8;
        CapivaSliderView vSlider = new CapivaSliderView(ctx);
        vSlider.setStyle(theme.accent, theme.low, theme.dim, theme.onAccent, PcIconDrawable.MUSIC);
        vSlider.setValue((float) curV / maxV);
        vSlider.setListener((f, fromUser) -> {
            if (!fromUser || am == null) return;
            try { am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(f * maxV), 0); }
            catch (Throwable ignored) {}
        });
        vRow.addView(vSlider, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout sndBtn = circleBtn(PcIconDrawable.SOUND_SLIDERS, false, this::renderSound);
        LayoutParams slp = new LayoutParams(PcTheme.dp(ctx, 34), PcTheme.dp(ctx, 34));
        slp.leftMargin = PcTheme.dp(ctx, 8);
        vRow.addView(sndBtn, slp);
        mainSection.addView(vRow, lm(0, 0, 0, 14));

        // 2 Wide tiles: Wi-Fi | Bluetooth
        LinearLayout wideRow = new LinearLayout(ctx);
        wideRow.setOrientation(HORIZONTAL);
        boolean wifiOn = isWifiEnabled(ctx);
        boolean btOn = isBtEnabled();
        LinearLayout wifiTile = buildWideTile(PcIconDrawable.WIFI, "Wi-Fi",
                wifiOn ? "Home Wi-Fi" : "Off", wifiOn,
                () -> { toggleWifi(ctx); renderMain(); }, this::renderWifi);
        LinearLayout btTile = buildWideTile(PcIconDrawable.BLUETOOTH, "Bluetooth",
                btOn ? "Pixel Buds" : "Off", btOn,
                () -> { toggleBt(ctx); renderMain(); }, this::renderBluetooth);
        LayoutParams w1 = new LayoutParams(0, PcTheme.dp(ctx, 52), 1f);
        w1.rightMargin = PcTheme.dp(ctx, 4);
        LayoutParams w2 = new LayoutParams(0, PcTheme.dp(ctx, 52), 1f);
        w2.leftMargin = PcTheme.dp(ctx, 4);
        wideRow.addView(wifiTile, w1);
        wideRow.addView(btTile, w2);
        mainSection.addView(wideRow, lm(0, 0, 0, 8));

        // 4-column grid of active tiles (gap 8dp, height 52dp)
        List<String> activeIds = PcConfig.getQsTilesOrder(ctx);
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        int gap = PcTheme.dp(ctx, 8);
        for (int i = 0; i < activeIds.size(); i++) {
            String id = activeIds.get(i);
            View tile = buildIconTile(id);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = PcTheme.dp(ctx, 52);
            glp.columnSpec = GridLayout.spec(i % 4, 1f);
            glp.rowSpec = GridLayout.spec(i / 4);
            glp.setMargins(i % 4 == 0 ? 0 : gap / 2, 0, i % 4 == 3 ? 0 : gap / 2, gap);
            grid.addView(tile, glp);
        }
        mainSection.addView(grid);
    }

    private LinearLayout buildWideTile(int iconType, String title, String sub, boolean on,
                                       Runnable onToggle, Runnable onOpenDetail) {
        Context ctx = getContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int p = PcTheme.dp(ctx, 5);
        box.setPadding(p, p, PcTheme.dp(ctx, 10), p);
        box.setBackground(PcTheme.roundedRect(theme.low, PcTheme.dp(ctx, 16)));

        FrameLayout ic = new FrameLayout(ctx);
        ic.setBackground(PcTheme.roundedRect(on ? theme.accent : theme.high, PcTheme.dp(ctx, 13)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, on ? theme.onAccent : theme.ink));
        int is = PcTheme.dp(ctx, 20);
        ic.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        ic.setOnClickListener(v -> onToggle.run());
        box.addView(ic, new LayoutParams(PcTheme.dp(ctx, 42), PcTheme.dp(ctx, 42)));

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(12.5f);
        t.setIncludeFontPadding(false);
        t.setTypeface(PcTheme.font(ctx, 500));
        t.setTextColor(theme.ink);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        TextView s = new TextView(ctx);
        s.setText(sub);
        s.setTextSize(10.5f);
        s.setIncludeFontPadding(false);
        s.setTypeface(PcTheme.font(ctx, 400));
        s.setTextColor(theme.dim);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = PcTheme.dp(ctx, 2);
        col.addView(s, slp);
        col.setOnClickListener(v -> onOpenDetail.run());
        LayoutParams clp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        clp.leftMargin = PcTheme.dp(ctx, 9);
        box.addView(col, clp);
        return box;
    }

    private View buildIconTile(String id) {
        Context ctx = getContext();
        int iconType = tileIcon(id);
        boolean on = isTileOn(ctx, id);
        FrameLayout f = new FrameLayout(ctx);
        float radius = PcTheme.dp(ctx, on ? 16 : 26);
        f.setBackground(PcTheme.roundedRect(on ? theme.accent : theme.low, radius));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, on ? theme.onAccent : theme.ink));
        int is = PcTheme.dp(ctx, 21);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setContentDescription(tileLabel(id));
        f.setOnClickListener(v -> handleTileClick(id));
        return f;
    }

    private void renderEditTiles() {
        Context ctx = getContext();
        showDetail("Edit tiles", "Done", this::renderMain);
        ScrollView sv = new ScrollView(ctx);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(VERTICAL);
        List<String> active = PcConfig.getQsTilesOrder(ctx);
        for (String id : PcConfig.ALL_OPTIONAL_TILES) {
            boolean shown = active.contains(id);
            LinearLayout row = detailRow(tileIcon(id), tileLabel(id), shown ? "Shown" : "Hidden", shown, () -> {
                PcConfig.toggleTileActive(ctx, id);
                renderEditTiles();
            });
            list.addView(row, lm(0, 0, 0, 4));
        }
        sv.addView(list);
        detailSection.addView(sv, new LayoutParams(LayoutParams.MATCH_PARENT, PcTheme.dp(ctx, 280)));

        TextView reset = new TextView(ctx);
        reset.setText("Reset to default");
        reset.setTextSize(13);
        reset.setGravity(Gravity.CENTER);
        reset.setTypeface(PcTheme.font(ctx, 500));
        reset.setTextColor(theme.accent);
        reset.setPadding(0, PcTheme.dp(ctx, 10), 0, PcTheme.dp(ctx, 4));
        reset.setOnClickListener(v -> {
            PcConfig.resetQsTiles(ctx);
            renderEditTiles();
        });
        detailSection.addView(reset);
    }

    private void renderSound() {
        Context ctx = getContext();
        showDetail("Sound", null, () -> launchSetting(Settings.ACTION_SOUND_SETTINGS));
        detailSection.addView(detailRow(PcIconDrawable.MUSIC, "This device", "Selected", true, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.BLUETOOTH, "Pixel Buds", "Available", false, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.SOUND_SLIDERS, "Soundscapes", "Ambient audio", false, () -> {}), lm(0, 0, 0, 4));
    }

    private void renderWifi() {
        Context ctx = getContext();
        boolean on = isWifiEnabled(ctx);
        showDetail("Wi-Fi", null, () -> launchSetting(Settings.ACTION_WIFI_SETTINGS));
        detailSection.addView(detailRow(PcIconDrawable.WIFI, "Use Wi-Fi", on ? "On" : "Off", on, () -> {
            toggleWifi(ctx); renderWifi();
        }), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.WIFI, "Home Wi-Fi", on ? "Connected" : "Saved", on, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.WIFI, "Studio 5G", "Saved", false, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.WIFI, "Pixel Hotspot", "Saved", false, () -> {}), lm(0, 0, 0, 4));
    }

    private void renderBluetooth() {
        Context ctx = getContext();
        boolean on = isBtEnabled();
        showDetail("Bluetooth", null, () -> launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS));
        detailSection.addView(detailRow(PcIconDrawable.BLUETOOTH, "Use Bluetooth", on ? "On" : "Off", on, () -> {
            toggleBt(ctx); renderBluetooth();
        }), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.BLUETOOTH, "Pixel Buds", on ? "Connected" : "Paired", on, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.KEYBOARD, "Wireless keyboard", "Paired", false, () -> {}), lm(0, 0, 0, 6));
        detailSection.addView(detailRow(PcIconDrawable.HOME_ICON, "Pixel phone", "Paired", false, () -> {}), lm(0, 0, 0, 4));
    }

    private void showDetail(String titleText, String actionText, Runnable onAction) {
        Context ctx = getContext();
        mainSection.setVisibility(GONE);
        detailSection.removeAllViews();
        detailSection.setVisibility(VISIBLE);

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconBtn(PcIconDrawable.ARROW_BACK, 34, this::renderMain));
        TextView tv = new TextView(ctx);
        tv.setText(titleText);
        tv.setTextSize(17);
        tv.setTypeface(PcTheme.font(ctx, 500));
        tv.setTextColor(theme.ink);
        LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = PcTheme.dp(ctx, 8);
        head.addView(tv, tlp);

        if (actionText != null) {
            TextView done = new TextView(ctx);
            done.setText(actionText);
            done.setTextSize(13);
            done.setTypeface(PcTheme.font(ctx, 500));
            done.setTextColor(theme.onAccent);
            done.setPadding(PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 6));
            done.setBackground(PcTheme.roundedRect(theme.accent, PcTheme.dp(ctx, 18)));
            done.setOnClickListener(v -> onAction.run());
            head.addView(done);
        } else {
            head.addView(iconBtn(PcIconDrawable.SETTINGS, 34, onAction));
        }
        detailSection.addView(head, lm(0, 0, 0, 12));
    }

    private LinearLayout detailRow(int iconType, String title, String sub, boolean active, Runnable onClick) {
        Context ctx = getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10));
        row.setBackground(PcTheme.roundedRect(theme.low, PcTheme.dp(ctx, 16)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, active ? theme.accent : theme.ink));
        row.addView(iv, new LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20)));
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setTypeface(PcTheme.font(ctx, 500));
        t.setTextColor(theme.ink);
        TextView s = new TextView(ctx);
        s.setText(sub);
        s.setTextSize(11.5f);
        s.setTypeface(PcTheme.font(ctx, 400));
        s.setTextColor(active ? theme.accent : theme.dim);
        col.addView(t);
        col.addView(s);
        LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = PcTheme.dp(ctx, 12);
        row.addView(col, clp);
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    private FrameLayout iconBtn(int iconType, int sizeDp, Runnable onClick) {
        Context ctx = getContext();
        FrameLayout f = new FrameLayout(ctx);
        int s = PcTheme.dp(ctx, sizeDp);
        f.setLayoutParams(new LayoutParams(s, s));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, theme.ink));
        int is = PcTheme.dp(ctx, 20);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private FrameLayout circleBtn(int iconType, boolean active, Runnable onClick) {
        Context ctx = getContext();
        FrameLayout f = new FrameLayout(ctx);
        f.setBackground(PcTheme.roundedRect(active ? theme.accent : theme.low, PcTheme.dp(ctx, 17)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, active ? theme.onAccent : theme.ink));
        int is = PcTheme.dp(ctx, 18);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private void showPowerPopup(View anchor) {
        PopupMenu pm = new PopupMenu(getContext(), anchor);
        pm.getMenu().add(0, 1, 0, "Lock desktop");
        pm.getMenu().add(0, 2, 1, "Restart desktop");
        pm.getMenu().add(0, 3, 2, "Power off");
        pm.setOnMenuItemClickListener(item -> {
            host.closePopups();
            if (item.getItemId() == 1) host.requestPowerAction("lock");
            else if (item.getItemId() == 2) host.requestPowerAction("restart");
            else host.requestPowerAction("power");
            return true;
        });
        pm.show();
    }

    private boolean isTileOn(Context ctx, String id) {
        switch (id) {
            case "dark": return !PcConfig.isLightTheme(ctx);
            case "night": return PcConfig.isNightLight(ctx);
            case "dnd":
                try {
                    NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                    return nm != null && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
                } catch (Throwable ignored) { return false; }
            case "airplane":
                return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
            case "mic":
                return PcConfig.getBool(ctx, "gg_mic_on", true);
            case "video":
                return PcConfig.getBool(ctx, "gg_cam_on", true);
            default:
                return false;
        }
    }

    private void handleTileClick(String id) {
        Context ctx = getContext();
        switch (id) {
            case "dark":
                PcConfig.setLightTheme(ctx, !PcConfig.isLightTheme(ctx));
                host.refreshAll();
                renderMain();
                break;
            case "night":
                PcConfig.setNightLight(ctx, !PcConfig.isNightLight(ctx));
                host.refreshAll();
                renderMain();
                break;
            case "mic":
                PcConfig.putBool(ctx, "gg_mic_on", !PcConfig.getBool(ctx, "gg_mic_on", true));
                renderMain();
                break;
            case "video":
                PcConfig.putBool(ctx, "gg_cam_on", !PcConfig.getBool(ctx, "gg_cam_on", true));
                renderMain();
                break;
            case "dnd":
                try {
                    NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                        boolean cur = nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
                        nm.setInterruptionFilter(cur ? NotificationManager.INTERRUPTION_FILTER_ALL
                                : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                    } else {
                        launchSetting(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS);
                    }
                } catch (Throwable ignored) {}
                renderMain();
                break;
            case "cast": launchSetting(Settings.ACTION_CAST_SETTINGS); break;
            case "airplane": launchSetting(Settings.ACTION_AIRPLANE_MODE_SETTINGS); break;
            case "hotspot": launchSetting(Settings.ACTION_WIRELESS_SETTINGS); break;
            case "saver": launchSetting(Settings.ACTION_BATTERY_SAVER_SETTINGS); break;
            case "record":
                host.closePopups();
                host.requestPowerAction("screenshot");
                break;
            case "style":
                host.closePopups();
                Intent wi = new Intent(ctx, DesktopSettingsActivity.class);
                wi.putExtra("page", "wallpaper");
                PcOverlayService.launchFreeform(ctx, wi);
                break;
            case "calc":
                host.closePopups();
                launchPkgOrToast(ctx, "com.google.android.calculator", "com.android.calculator2", "Calculator");
                break;
            case "calendar":
                host.closePopups();
                launchPkgOrToast(ctx, "com.google.android.calendar", "com.android.calendar", "Calendar");
                break;
            case "note":
                host.closePopups();
                launchPkgOrToast(ctx, "com.google.android.keep", "", "Quick note");
                break;
            case "qr":
                host.closePopups();
                Toast.makeText(ctx, "QR scanner ready", Toast.LENGTH_SHORT).show();
                break;
            case "audio":
                renderSound();
                break;
        }
    }

    private void launchPkgOrToast(Context ctx, String p1, String p2, String label) {
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(p1);
            if (i == null && !p2.isEmpty()) i = ctx.getPackageManager().getLaunchIntentForPackage(p2);
            if (i != null) {
                PcOverlayService.launchFreeform(ctx, i);
                return;
            }
        } catch (Throwable ignored) {}
        Toast.makeText(ctx, label + " not installed", Toast.LENGTH_SHORT).show();
    }

    private void launchSetting(String action) {
        host.closePopups();
        try {
            PcOverlayService.launchFreeform(getContext(), new Intent(action));
        } catch (Throwable ignored) {
            try { PcOverlayService.launchFreeform(getContext(), new Intent(Settings.ACTION_SETTINGS)); }
            catch (Throwable ignored2) {}
        }
    }

    private boolean isWifiEnabled(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return wm != null && wm.isWifiEnabled();
        } catch (Throwable ignored) { return true; }
    }

    private void toggleWifi(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) wm.setWifiEnabled(!wm.isWifiEnabled());
        } catch (Throwable ignored) {
            launchSetting(Settings.ACTION_WIFI_SETTINGS);
        }
    }

    private boolean isBtEnabled() {
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            return ba != null && ba.isEnabled();
        } catch (Throwable ignored) { return false; }
    }

    private void toggleBt(Context ctx) {
        launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    private static int tileIcon(String id) {
        switch (id) {
            case "note": return PcIconDrawable.NOTES;
            case "record": return PcIconDrawable.RECORD;
            case "dnd": return PcIconDrawable.MODES;
            case "cast": return PcIconDrawable.CAST;
            case "airplane": return PcIconDrawable.AIRPLANE;
            case "hotspot": return PcIconDrawable.HOTSPOT;
            case "saver": return PcIconDrawable.BATTERY_SAVER;
            case "dark": return PcIconDrawable.DARK_MODE;
            case "qr": return PcIconDrawable.QR;
            case "mic": return PcIconDrawable.MIC;
            case "video": return PcIconDrawable.CAMERA;
            case "calc": return PcIconDrawable.CALC;
            case "night": return PcIconDrawable.NIGHT_LIGHT;
            case "audio": return PcIconDrawable.MUSIC;
            case "style": return PcIconDrawable.WALLPAPER;
            case "calendar": return PcIconDrawable.CALENDAR;
            default: return PcIconDrawable.SETTINGS;
        }
    }

    private static String tileLabel(String id) {
        switch (id) {
            case "note": return "Quick note";
            case "record": return "Screen record";
            case "dnd": return "Do Not Disturb";
            case "cast": return "Cast";
            case "airplane": return "Airplane mode";
            case "hotspot": return "Hotspot";
            case "saver": return "Battery Saver";
            case "dark": return "Dark theme";
            case "qr": return "QR scanner";
            case "mic": return "Microphone access";
            case "video": return "Camera access";
            case "calc": return "Calculator";
            case "night": return "Night Light";
            case "audio": return "Soundscapes";
            case "style": return "Wallpaper & style";
            case "calendar": return "Calendar";
            default: return id;
        }
    }

    private LayoutParams lm(int l, int t, int r, int b) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(PcTheme.dp(getContext(), l), PcTheme.dp(getContext(), t),
                PcTheme.dp(getContext(), r), PcTheme.dp(getContext(), b));
        return lp;
    }
}
