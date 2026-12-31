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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Golden Gate layout backed by Android settings, radio and audio services. */
public final class ControlCenterView extends LinearLayout {
    public interface Host {
        void closePopups();
        void requestPowerAction(String action);
    }

    private final Host host;
    private CapivaSliderView brightness, volume;
    private String detail = "";
    private LinearLayout wideRow;
    private LinearLayout wifiListBox;
    private LinearLayout btListBox;
    private TextView btScanStatusTv;
    private final java.util.Map<String, android.bluetooth.BluetoothDevice> foundBt = new java.util.LinkedHashMap<>();
    private boolean btScanning = false;
    private final android.content.BroadcastReceiver changes = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String act = intent.getAction();
            if ("android.media.VOLUME_CHANGED_ACTION".equals(act)) syncSliders();
            else if (android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(act)
                    || NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(act)
                    || Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(act)) {
                if (detail.isEmpty()) renderMain();
            } else if (android.bluetooth.BluetoothDevice.ACTION_FOUND.equals(act)) {
                android.bluetooth.BluetoothDevice dev = intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
                if (dev != null && dev.getAddress() != null) {
                    foundBt.put(dev.getAddress(), dev);
                    if ("Bluetooth".equals(detail)) renderBluetoothListOnly();
                }
            } else if (android.bluetooth.BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(act)) {
                if ("Bluetooth".equals(detail)) renderBluetoothListOnly();
                else refreshRadios();
            } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(act)) {
                btScanning = false;
                if ("Bluetooth".equals(detail)) renderBluetoothListOnly();
            } else if (WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.equals(act)) {
                if ("Internet".equals(detail)) renderWifiListOnly();
            } else refreshRadios();
        }
    };
    private final android.database.ContentObserver display = new android.database.ContentObserver(new android.os.Handler(android.os.Looper.getMainLooper())) {
        @Override public void onChange(boolean self, android.net.Uri uri) {
            if (!isAttachedToWindow()) return;
            if (Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS).equals(uri)) syncSliders();
            else if (detail.isEmpty()) renderMain();
        }
    };

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Context ctx = getContext();
        android.content.IntentFilter filter = new android.content.IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        filter.addAction(android.bluetooth.BluetoothDevice.ACTION_FOUND);
        filter.addAction(android.bluetooth.BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        filter.addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        filter.addAction("android.media.VOLUME_CHANGED_ACTION");
        // Only re-read state from the OS; never act on untrusted broadcast extras.
        ctx.registerReceiver(changes, filter, Context.RECEIVER_EXPORTED);
        ctx.getContentResolver().registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, display);
        ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor("night_display_activated"), false, display);
    }

    @Override protected void onDetachedFromWindow() {
        stopBtDiscovery();
        try { getContext().unregisterReceiver(changes); } catch (Throwable ignored) {}
        try { getContext().getContentResolver().unregisterContentObserver(display); } catch (Throwable ignored) {}
        super.onDetachedFromWindow();
    }

    private void stopBtDiscovery() {
        if (!btScanning) return;
        btScanning = false;
        try {
            BluetoothAdapter a = SystemState.adapter(getContext());
            if (a != null && a.isDiscovering()) a.cancelDiscovery();
        } catch (SecurityException ignored) {}
    }

    private void syncSliders() {
        int value = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1);
        brightness.setEnabled(value >= 0);
        brightness.setAlpha(value >= 0 ? 1f : .4f);
        if (value >= 0) brightness.setValue(value / 255f);
        AudioManager audio = getContext().getSystemService(AudioManager.class);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        volume.setEnabled(!audio.isVolumeFixed() && max > 0);
        volume.setAlpha(volume.isEnabled() ? 1f : .4f);
        if (max > 0) volume.setValue((float) audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max);
    }

    // Adaptive Control Center palette: Light keeps #B1CBD0 / #1C6872; Dark uses sleek slate-teal
    private int CC_BG;
    private final int CC_ACTIVE = 0xFF1C6872;
    private final int CC_ACTIVE_ICON_BG = 0xFF287680;
    private int CC_TILE;
    private int CC_ICON_CIRCLE;
    private int CC_TILE_DISABLED;
    private int CC_INK;
    private int CC_DIM;
    private final int CC_ON_ACTIVE = 0xFFEBFCFF;
    private int CC_DISABLED_INK;

    private final LinearLayout mainSection;
    private final LinearLayout detailSection;

    private void applyPalette(Context ctx) {
        boolean light = PcConfig.isLightTheme(ctx);
        CC_BG = light ? 0xFFB1CBD0 : 0xFF142428;
        CC_TILE = light ? 0xFFD6E4E7 : 0xFF1E3439;
        CC_ICON_CIRCLE = light ? 0xFFE3EDEF : 0xFF264047;
        CC_TILE_DISABLED = light ? 0xFFB9CED2 : 0xFF192B2F;
        CC_INK = light ? 0xFF2A3436 : 0xFFE6F4F6;
        CC_DIM = light ? 0xFF4B5E62 : 0xFF9BB5BA;
        CC_DISABLED_INK = light ? 0xFF96A8AB : 0xFF5D767B;
    }

    public ControlCenterView(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        applyPalette(ctx);

        setOrientation(VERTICAL);
        int pad = PcTheme.dp(ctx, 16);
        setPadding(pad, pad, pad, pad);
        setBackground(PcTheme.roundedRect(CC_BG, PcTheme.dp(ctx, 32)));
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
        stopBtDiscovery();
        detail = "";
        wifiListBox = null;
        btListBox = null;
        btScanStatusTv = null;
        Context ctx = getContext();
        applyPalette(ctx);
        setBackground(PcTheme.roundedRect(CC_BG, PcTheme.dp(ctx, 32)));
        mainSection.removeAllViews();
        mainSection.setVisibility(VISIBLE);
        detailSection.setVisibility(GONE);

        // Header row: [Pencil] [Filled Gear] ... [Power v] (exact CapivaOS bare icons on #B1CBD0)
        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout editBtn = iconBtn(PcIconDrawable.PENCIL, 34, this::renderEditTiles);
        describe(editBtn, "Edit tiles");
        actions.addView(editBtn);
        View sp1 = new View(ctx);
        actions.addView(sp1, new LayoutParams(PcTheme.dp(ctx, 6), 1));
        FrameLayout setBtn = iconBtn(PcIconDrawable.SETTINGS_FILLED, 34, () -> launchSetting(Settings.ACTION_SETTINGS));
        describe(setBtn, "Settings");
        actions.addView(setBtn);
        actions.addView(new View(ctx), new LayoutParams(0, 1, 1f));

        // Bare Power + chevron dropdown (no background pill, exact match to 04-quick-settings.png)
        LinearLayout pwr = new LinearLayout(ctx);
        pwr.setOrientation(HORIZONTAL);
        pwr.setGravity(Gravity.CENTER);
        pwr.setPadding(PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 6));
        ImageView piv = new ImageView(ctx);
        piv.setImageDrawable(new PcIconDrawable(PcIconDrawable.POWER, CC_INK));
        pwr.addView(piv, new LayoutParams(PcTheme.dp(ctx, 23), PcTheme.dp(ctx, 23)));
        ImageView ch = new ImageView(ctx);
        ch.setImageDrawable(new PcIconDrawable(PcIconDrawable.CHEVRON_DOWN, CC_INK));
        LayoutParams chlp = new LayoutParams(PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 14));
        chlp.leftMargin = PcTheme.dp(ctx, 4);
        pwr.addView(ch, chlp);
        describe(pwr, "Power menu");
        pwr.setOnClickListener(v -> renderPowerMenu());
        actions.addView(pwr);
        mainSection.addView(actions, lm(0, 0, 0, 14));

        // Row 1: Full-width Brightness slider (32dp track, 40dp thumb, trailing filled gear inside right track)
        CapivaSliderView bSlider = new CapivaSliderView(ctx);
        bSlider.setStyle(CC_ACTIVE, CC_TILE, CC_INK, CC_ON_ACTIVE, PcIconDrawable.SUN);
        brightness = bSlider;
        brightness.setContentDescription("Display brightness");
        bSlider.setListener((f, fromUser) -> {
            if (!fromUser) return;
            try {
                android.content.ContentResolver cr = ctx.getContentResolver();
                if (Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) != 0
                        && !Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)) {
                    launchSetting(Settings.ACTION_DISPLAY_SETTINGS);
                    return;
                }
                if (!Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, Math.max(5, Math.round(f * 255f))))
                    launchSetting(Settings.ACTION_DISPLAY_SETTINGS);
            } catch (SecurityException denied) { launchSetting(Settings.ACTION_DISPLAY_SETTINGS); }
        });
        mainSection.addView(bSlider, lm(0, 0, 0, 8));

        // Row 2: Volume slider (music note inside right track) + 32dp filled teal 3-dots circle button
        LinearLayout vRow = new LinearLayout(ctx);
        vRow.setOrientation(HORIZONTAL);
        vRow.setGravity(Gravity.CENTER_VERTICAL);
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        int maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        CapivaSliderView vSlider = new CapivaSliderView(ctx);
        vSlider.setStyle(CC_ACTIVE, CC_TILE, CC_INK, CC_ON_ACTIVE, PcIconDrawable.MUSIC);
        volume = vSlider;
        volume.setContentDescription("Media volume");
        syncSliders();
        vSlider.setListener((f, fromUser) -> {
            if (!fromUser) return;
            try {
                int level = Math.round(f * maxV);
                if (level != am.getStreamVolume(AudioManager.STREAM_MUSIC)) am.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0);
                syncSliders();
            } catch (SecurityException denied) { launchSetting(Settings.ACTION_SOUND_SETTINGS); }
        });
        vRow.addView(vSlider, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout sndBtn = circleBtn(PcIconDrawable.MORE_VERT, true, this::renderSound);
        LayoutParams slp = new LayoutParams(PcTheme.dp(ctx, 32), PcTheme.dp(ctx, 32));
        slp.leftMargin = PcTheme.dp(ctx, 8);
        describe(sndBtn, "Audio streams");
        vRow.addView(sndBtn, slp);
        mainSection.addView(vRow, lm(0, 0, 0, 18));

        // Rows 3 & 4: 2x2 Wide pill tiles (Wi-Fi | Bluetooth / Cast | Modes)
        wideRow = new LinearLayout(ctx);
        wideRow.setOrientation(VERTICAL);
        refreshRadios();
        mainSection.addView(wideRow, lm(0, 0, 0, 8));

        // Rows 5 & 6: 4-column grid of small 56dp pill/rounded-square tiles (8dp gap)
        List<String> activeIds = PcConfig.getQsTilesOrder(ctx);
        activeIds.removeIf(id -> !available(id));
        GridLayout grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        int gap = PcTheme.dp(ctx, 8);
        for (int i = 0; i < activeIds.size(); i++) {
            String id = activeIds.get(i);
            View tile = buildIconTile(id);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = PcTheme.dp(ctx, 56);
            glp.columnSpec = GridLayout.spec(i % 4, 1f);
            glp.rowSpec = GridLayout.spec(i / 4);
            glp.setMargins(i % 4 == 0 ? 0 : gap / 2, 0, i % 4 == 3 ? 0 : gap / 2,
                    i / 4 < (activeIds.size() - 1) / 4 ? gap : 0);
            grid.addView(tile, glp);
        }
        mainSection.addView(grid);
    }

    void refreshRadios() {
        if (wideRow == null) return;
        if ("Internet".equals(detail)) { renderWifi(); return; }
        if ("Bluetooth".equals(detail)) { renderBluetooth(); return; }
        if ("Modes".equals(detail)) { renderModes(); return; }
        Context ctx = getContext();
        wideRow.removeAllViews();
        wideRow.setOrientation(VERTICAL);

        boolean wifiOn = isWifiEnabled(ctx);
        boolean ethOn = "Ethernet".equals(SystemState.connection(ctx));
        boolean btOn = isBtEnabled();
        boolean dndOn = isTileOn(ctx, "dnd");
        String wifiSub = wifiOn ? SystemState.wifi(ctx) : (ethOn ? "Connected" : "");
        String btSub = btOn ? SystemState.bluetooth(ctx) : "";
        if ("On".equals(wifiSub) || "Off".equals(wifiSub) || "Unavailable".equals(wifiSub)) wifiSub = "";
        if ("On".equals(btSub) || "Off".equals(btSub) || "Unavailable".equals(btSub)) btSub = "";

        LinearLayout row1 = new LinearLayout(ctx);
        row1.setOrientation(HORIZONTAL);
        int netIcon = (ethOn && !wifiOn) ? PcIconDrawable.ETHERNET
                : (wifiOn ? PcIconDrawable.WIFI : PcIconDrawable.WIFI_OFF);
        String netTitle = (ethOn && !wifiOn) ? "Ethernet" : "Wi-Fi";
        boolean netActive = wifiOn || ethOn;
        LinearLayout wifiTile = buildWideTile(netIcon, netTitle, wifiSub, netActive,
                () -> toggleWifi(ctx), this::renderWifi);
        LinearLayout btTile = buildWideTile(btOn ? PcIconDrawable.BLUETOOTH : PcIconDrawable.BLUETOOTH_OFF,
                "Bluetooth", btSub, btOn, () -> toggleBt(ctx), this::renderBluetooth);
        LayoutParams w1 = new LayoutParams(0, PcTheme.dp(ctx, 56), 1f);
        w1.rightMargin = PcTheme.dp(ctx, 4);
        LayoutParams w2 = new LayoutParams(0, PcTheme.dp(ctx, 56), 1f);
        w2.leftMargin = PcTheme.dp(ctx, 4);
        row1.addView(wifiTile, w1);
        row1.addView(btTile, w2);
        wideRow.addView(row1, lm(0, 0, 0, 8));

        LinearLayout row2 = new LinearLayout(ctx);
        row2.setOrientation(HORIZONTAL);
        LinearLayout castTile = buildWideTile(PcIconDrawable.CAST, "Cast", "", false,
                this::renderCast, this::renderCast);
        LinearLayout modesTile = buildWideTile(PcIconDrawable.MODES, "Modes", dndOn ? "On" : "", dndOn,
                () -> toggleDnd(ctx, false), this::renderModes);
        LayoutParams w3 = new LayoutParams(0, PcTheme.dp(ctx, 56), 1f);
        w3.rightMargin = PcTheme.dp(ctx, 4);
        LayoutParams w4 = new LayoutParams(0, PcTheme.dp(ctx, 56), 1f);
        w4.leftMargin = PcTheme.dp(ctx, 4);
        row2.addView(castTile, w3);
        row2.addView(modesTile, w4);
        wideRow.addView(row2);
    }

    private static void describe(View view, String label) {
        view.setContentDescription(label);
        view.setTooltipText(label);
    }

    private LinearLayout buildWideTile(int iconType, String title, String sub, boolean on,
                                       Runnable onToggle, Runnable onOpenDetail) {
        Context ctx = getContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 6));
        box.setBackground(PcTheme.roundedRect(on ? CC_ACTIVE : CC_TILE, PcTheme.dp(ctx, 28)));

        FrameLayout ic = new FrameLayout(ctx);
        ic.setBackground(PcTheme.roundedRect(on ? CC_ACTIVE_ICON_BG : CC_ICON_CIRCLE, PcTheme.dp(ctx, 20)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, on ? CC_ON_ACTIVE : CC_INK));
        int is = PcTheme.dp(ctx, 21);
        ic.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        describe(ic, "Toggle " + title);
        ic.setOnClickListener(v -> onToggle.run());
        box.setOnClickListener(v -> onOpenDetail.run());
        box.addView(ic, new LayoutParams(PcTheme.dp(ctx, 40), PcTheme.dp(ctx, 40)));

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(14f);
        t.setIncludeFontPadding(false);
        t.setTypeface(PcTheme.font(ctx, 600));
        t.setTextColor(on ? CC_ON_ACTIVE : CC_INK);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(ctx);
            s.setText(sub);
            s.setTextSize(11f);
            s.setIncludeFontPadding(false);
            s.setTypeface(PcTheme.font(ctx, 400));
            s.setTextColor(on ? PcTheme.withAlpha(CC_ON_ACTIVE, 0xCC) : CC_DIM);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            slp.topMargin = PcTheme.dp(ctx, 2);
            col.addView(s, slp);
        }
        col.setOnClickListener(v -> onOpenDetail.run());
        LayoutParams clp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        clp.leftMargin = PcTheme.dp(ctx, 10);
        box.addView(col, clp);
        return box;
    }

    private View buildIconTile(String id) {
        Context ctx = getContext();
        int iconType = tileIcon(id);
        boolean disabled = "home".equals(id) && !SystemState.supports(ctx, "android.service.controls.ControlsProviderService")
                && !SystemState.supports(ctx, "android.settings.DEVICE_CONTROLS_SETTINGS");
        boolean on = !disabled && isTileOn(ctx, id);
        FrameLayout f = new FrameLayout(ctx);
        float radius = PcTheme.dp(ctx, on ? 16 : 28);
        int bg = disabled ? CC_TILE_DISABLED : (on ? CC_ACTIVE : CC_TILE);
        int fg = disabled ? CC_DISABLED_INK : (on ? CC_ON_ACTIVE : CC_INK);
        f.setBackground(PcTheme.roundedRect(bg, radius));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, fg));
        int is = PcTheme.dp(ctx, 25);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        describe(f, tileLabel(id));
        f.setOnClickListener(v -> handleTileClick(id));
        return f;
    }

    private void renderEditTiles() {
        Context ctx = getContext();
        showDetail("Edit tiles", "Show, hide & reorder", null, null);
        ScrollView sv = new ScrollView(ctx);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(VERTICAL);
        List<String> active = PcConfig.getQsTilesOrder(ctx);
        List<String> displayOrder = new java.util.ArrayList<>();
        for (String id : active) {
            if (available(id) && !displayOrder.contains(id)) displayOrder.add(id);
        }
        for (String id : PcConfig.ALL_OPTIONAL_TILES) {
            if (available(id) && !displayOrder.contains(id)) displayOrder.add(id);
        }
        for (String id : displayOrder) {
            final boolean shown = active.contains(id);
            final int pos = active.indexOf(id);

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 9), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 9));
            row.setBackground(PcTheme.roundedRect(shown ? CC_ICON_CIRCLE : CC_TILE, PcTheme.dp(ctx, 20)));

            FrameLayout badge = new FrameLayout(ctx);
            badge.setBackground(PcTheme.roundedRect(shown ? CC_ACTIVE : CC_TILE_DISABLED, PcTheme.dp(ctx, 16)));
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(new PcIconDrawable(tileIcon(id), shown ? CC_ON_ACTIVE : CC_INK));
            badge.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 18), Gravity.CENTER));
            row.addView(badge, new LayoutParams(PcTheme.dp(ctx, 34), PcTheme.dp(ctx, 34)));

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(VERTICAL);
            TextView t = new TextView(ctx);
            t.setText(tileLabel(id));
            t.setTextSize(13.5f);
            t.setIncludeFontPadding(false);
            t.setTypeface(PcTheme.font(ctx, 500));
            t.setTextColor(CC_INK);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            TextView s = new TextView(ctx);
            s.setText(shown ? ("Shown · #" + (pos + 1)) : "Hidden");
            s.setTextSize(11f);
            s.setIncludeFontPadding(false);
            s.setTypeface(PcTheme.font(ctx, 400));
            s.setTextColor(shown ? CC_ACTIVE : CC_DIM);
            col.addView(t);
            LayoutParams slp2 = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            slp2.topMargin = PcTheme.dp(ctx, 2);
            col.addView(s, slp2);
            LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = PcTheme.dp(ctx, 10);
            row.addView(col, clp);

            if (shown) {
                row.addView(smallIconBtn(PcIconDrawable.CHEVRON_UP, "Move up", pos > 0, () -> {
                    PcConfig.moveTileActive(ctx, id, -1);
                    renderEditTiles();
                }));
                row.addView(smallIconBtn(PcIconDrawable.CHEVRON_DOWN, "Move down", pos < active.size() - 1, () -> {
                    PcConfig.moveTileActive(ctx, id, 1);
                    renderEditTiles();
                }));
            }
            View sw = buildM3Switch(shown, () -> {
                PcConfig.toggleTileActive(ctx, id);
                renderEditTiles();
            });
            LayoutParams swlp = new LayoutParams(PcTheme.dp(ctx, 48), PcTheme.dp(ctx, 28));
            swlp.leftMargin = PcTheme.dp(ctx, 6);
            row.addView(sw, swlp);
            row.setOnClickListener(v -> {
                PcConfig.toggleTileActive(ctx, id);
                renderEditTiles();
            });
            list.addView(row, lm(0, 0, 0, 5));
        }
        sv.addView(list);
        detailSection.addView(sv, new LayoutParams(LayoutParams.MATCH_PARENT, PcTheme.dp(ctx, 348)));
        detailSection.addView(buildFooter("Reset", () -> {
            PcConfig.resetQsTiles(ctx);
            renderEditTiles();
        }, "Done", this::renderMain), lm(0, 12, 0, 0));
    }

    private boolean available(String id) {
        Context ctx = getContext();
        switch (id) {
            case "night": return SystemState.hasNightLight(ctx);
            case "cast": return SystemState.supports(ctx, Settings.ACTION_CAST_SETTINGS);
            case "hotspot": return SystemState.supports(ctx, "android.settings.TETHER_SETTINGS");
            case "note": return ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.keep") != null;
            case "calc": return ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.calculator") != null
                    || ctx.getPackageManager().getLaunchIntentForPackage("com.android.calculator2") != null;
            default: return java.util.Arrays.asList(PcConfig.ALL_OPTIONAL_TILES).contains(id);
        }
    }

    private void renderSound() {
        Context ctx = getContext();
        showDetail("Sound", "Volume levels", null, () -> launchSetting(Settings.ACTION_SOUND_SETTINGS));
        AudioManager audio = ctx.getSystemService(AudioManager.class);
        int[] streams = {
                AudioManager.STREAM_MUSIC,
                AudioManager.STREAM_ALARM,
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.STREAM_RING,
                AudioManager.STREAM_VOICE_CALL
        };
        String[] labels = { "Media", "Alarms", "Notifications", "Ring", "Call" };
        int[] icons = {
                PcIconDrawable.MUSIC,
                PcIconDrawable.ALARM_FILLED,
                PcIconDrawable.BELL,
                PcIconDrawable.BELL,
                PcIconDrawable.PHONE_CALL
        };
        for (int i = 0; i < streams.length; i++) {
            final int stream = streams[i];
            final int max = audio.getStreamMaxVolume(stream);
            if (max <= 0) continue;
            final int cur = audio.getStreamVolume(stream);

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(VERTICAL);
            card.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 7), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 7));
            card.setBackground(PcTheme.roundedRect(CC_ICON_CIRCLE, PcTheme.dp(ctx, 18)));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView lbl = new TextView(ctx);
            lbl.setText(labels[i]);
            lbl.setTextSize(12.5f);
            lbl.setIncludeFontPadding(false);
            lbl.setTypeface(PcTheme.font(ctx, 500));
            lbl.setTextColor(CC_INK);
            top.addView(lbl, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            final TextView valTv = new TextView(ctx);
            valTv.setText(cur + " / " + max);
            valTv.setTextSize(11f);
            valTv.setIncludeFontPadding(false);
            valTv.setTypeface(PcTheme.font(ctx, 500));
            valTv.setTextColor(CC_DIM);
            top.addView(valTv);
            card.addView(top, lm(2, 0, 2, 3));

            CapivaSliderView sl = new CapivaSliderView(ctx);
            sl.setCompact(true);
            sl.setStyle(CC_ACTIVE, CC_TILE, CC_INK, CC_ON_ACTIVE, icons[i]);
            sl.setValue((float) cur / max);
            sl.setEnabled(!audio.isVolumeFixed());
            sl.setListener((f, fromUser) -> {
                if (!fromUser) return;
                try {
                    int lvl = Math.round(f * max);
                    audio.setStreamVolume(stream, lvl, 0);
                    valTv.setText(lvl + " / " + max);
                    if (stream == AudioManager.STREAM_MUSIC) syncSliders();
                } catch (SecurityException denied) {
                    launchSetting(Settings.ACTION_SOUND_SETTINGS);
                }
            });
            card.addView(sl);
            detailSection.addView(card, lm(0, 0, 0, 5));
        }
        detailSection.addView(buildFooter("Sound settings", () -> launchSetting(Settings.ACTION_SOUND_SETTINGS),
                "Done", this::renderMain), lm(0, 6, 0, 0));
    }

    private void renderPowerMenu() {
        Context ctx = getContext();
        showDetail("Power", "Desktop session actions", null, null);
        GridLayout g = new GridLayout(ctx);
        g.setColumnCount(2);
        int gap = PcTheme.dp(ctx, 8);
        String[] labels = { "Lock desktop", "Screenshot", "Restart", "Power off" };
        int[] icons = { PcIconDrawable.LOCK, PcIconDrawable.SCREEN_CAPTURE, PcIconDrawable.RESTART, PcIconDrawable.POWER };
        Runnable[] actions = {
                () -> { host.closePopups(); host.requestPowerAction("lock"); },
                () -> { host.closePopups(); host.requestPowerAction("screenshot"); },
                () -> { host.closePopups(); host.requestPowerAction("power"); },
                () -> { host.closePopups(); host.requestPowerAction("power"); }
        };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 16), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 16));
            card.setBackground(PcTheme.roundedRect(idx >= 2 ? CC_ICON_CIRCLE : CC_TILE, PcTheme.dp(ctx, 24)));
            FrameLayout badge = new FrameLayout(ctx);
            badge.setBackground(PcTheme.roundedRect(idx >= 2 ? CC_ACTIVE : CC_ICON_CIRCLE, PcTheme.dp(ctx, 20)));
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(new PcIconDrawable(icons[i], idx >= 2 ? CC_ON_ACTIVE : CC_INK));
            badge.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 22), PcTheme.dp(ctx, 22), Gravity.CENTER));
            card.addView(badge, new LayoutParams(PcTheme.dp(ctx, 40), PcTheme.dp(ctx, 40)));
            TextView tv = new TextView(ctx);
            tv.setText(labels[i]);
            tv.setTextSize(13f);
            tv.setTypeface(PcTheme.font(ctx, 600));
            tv.setTextColor(CC_INK);
            LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = PcTheme.dp(ctx, 8);
            card.addView(tv, tlp);
            card.setOnClickListener(v -> actions[idx].run());

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            glp.columnSpec = GridLayout.spec(i % 2, 1f);
            glp.rowSpec = GridLayout.spec(i / 2);
            glp.setMargins(i % 2 == 0 ? 0 : gap / 2, 0, i % 2 == 1 ? 0 : gap / 2, i < 2 ? gap : 0);
            g.addView(card, glp);
        }
        detailSection.addView(g);
        detailSection.addView(buildFooter(null, null, "Cancel", this::renderMain), lm(0, 12, 0, 0));
    }

    private void renderCast() {
        Context ctx = getContext();
        showDetail("Cast", "Screen & nearby displays", null, () -> launchSetting(Settings.ACTION_CAST_SETTINGS));
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(VERTICAL);
        int found = 0;
        try {
            android.media.MediaRouter mr = (android.media.MediaRouter) ctx.getSystemService(Context.MEDIA_ROUTER_SERVICE);
            if (mr != null) {
                android.media.MediaRouter.RouteInfo def = mr.getDefaultRoute();
                int n = mr.getRouteCount();
                for (int i = 0; i < n; i++) {
                    android.media.MediaRouter.RouteInfo r = mr.getRouteAt(i);
                    if (r == null || r == def) continue;
                    CharSequence nm = r.getName(ctx);
                    if (nm == null || nm.length() == 0) continue;
                    boolean selected = r == mr.getSelectedRoute(android.media.MediaRouter.ROUTE_TYPE_LIVE_VIDEO);
                    list.addView(detailRow(PcIconDrawable.CAST, nm.toString(),
                            selected ? "Connected" : "Available display", selected,
                            () -> launchSetting(Settings.ACTION_CAST_SETTINGS)), lm(0, 0, 0, 6));
                    found++;
                }
            }
        } catch (Throwable ignored) {}
        if (found == 0) {
            list.addView(buildEmptyCard(ctx, PcIconDrawable.CAST, "No nearby devices found",
                    "Make sure your TV or display is on the same Wi-Fi network."));
        }
        detailSection.addView(list, lm(0, 0, 0, 6));
        detailSection.addView(buildActionPillRow(PcIconDrawable.CAST, "Cast screen to device",
                () -> launchSetting(Settings.ACTION_CAST_SETTINGS)));
        detailSection.addView(buildFooter("Cast settings", () -> launchSetting(Settings.ACTION_CAST_SETTINGS),
                "Done", this::renderMain), lm(0, 12, 0, 0));
    }

    private void renderModes() {
        Context ctx = getContext();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        int filter = NotificationManager.INTERRUPTION_FILTER_ALL;
        boolean access = false;
        try {
            if (nm != null) {
                filter = nm.getCurrentInterruptionFilter();
                access = nm.isNotificationPolicyAccessGranted();
            }
        } catch (Throwable ignored) {}
        boolean dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL;
        String sub = dndOn ? "Do Not Disturb is on" : "All notifications allowed";
        showDetail("Modes", sub, null, () -> launchSetting("android.settings.ZEN_MODE_SETTINGS"));

        detailSection.addView(buildSwitchCard(PcIconDrawable.MODES, "Do Not Disturb",
                dndOn ? "Active" : "Off", dndOn, () -> toggleDnd(ctx, true)), lm(0, 0, 0, 10));

        TextView hdr = sectionLabel(ctx, "Interruption level");
        detailSection.addView(hdr, lm(4, 0, 0, 6));

        int[] filters = {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                NotificationManager.INTERRUPTION_FILTER_ALARMS,
                NotificationManager.INTERRUPTION_FILTER_NONE
        };
        String[] labels = { "Priority only", "Alarms only", "Total silence" };
        String[] subs = { "Allow starred contacts & reminders", "Mute everything except alarms", "Silence all sound & vibration" };
        for (int i = 0; i < filters.length; i++) {
            final int fVal = filters[i];
            final boolean isSel = (filter == fVal);
            detailSection.addView(detailRow(PcIconDrawable.MODES, labels[i], subs[i], isSel, () -> {
                if (!setInterruption(nm, fVal)) launchSetting("android.settings.ZEN_MODE_SETTINGS");
                else renderModes();
            }), lm(0, 0, 0, 5));
        }
        if (!access) {
            detailSection.addView(subtleNote(ctx, "Android may ask permission in Modes settings."));
        }
        detailSection.addView(buildFooter("Manage modes", () -> launchSetting("android.settings.ZEN_MODE_SETTINGS"),
                "Done", this::renderMain), lm(0, 10, 0, 0));
    }

    private void toggleDnd(Context ctx, boolean stayInPanel) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        boolean on = isTileOn(ctx, "dnd");
        int target = on ? NotificationManager.INTERRUPTION_FILTER_ALL : NotificationManager.INTERRUPTION_FILTER_PRIORITY;
        if (setInterruption(nm, target)) {
            if (stayInPanel) renderModes();
            else refreshRadios();
        } else {
            launchSetting("android.settings.ZEN_MODE_SETTINGS");
        }
    }

    private boolean setInterruption(NotificationManager nm, int filter) {
        try {
            if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                nm.setInterruptionFilter(filter);
                return true;
            }
        } catch (SecurityException | IllegalStateException ignored) {}
        return false;
    }

    private ScrollView wifiScroller;
    private ScrollView btScroller;

    private void renderWifi() {
        Context ctx = getContext();
        boolean wifiOn = isWifiEnabled(ctx);
        String conn = SystemState.connection(ctx);
        String wifiName = SystemState.wifi(ctx);
        String sub = "Ethernet".equals(conn) ? "Ethernet connected"
                : (wifiOn && "Connected".equals(wifiName) ? "Connected to Wi-Fi"
                : (wifiOn && !"On".equals(wifiName) && !"Off".equals(wifiName) ? "Connected to " + wifiName
                : (wifiOn ? "Tap a network to connect" : "Wi-Fi is off")));

        showDetail("Internet", sub, () -> triggerWifiScan(ctx, true),
                () -> launchSetting(Settings.ACTION_WIFI_SETTINGS));

        // Top Material 3 Expressive Wi-Fi switch card (exact CapivaOS Internet QS detail)
        detailSection.addView(buildSwitchCard(wifiOn ? PcIconDrawable.WIFI : PcIconDrawable.WIFI_OFF,
                "Wi-Fi", wifiOn ? "On" : "Off", wifiOn, () -> toggleWifi(ctx)), lm(0, 0, 0, 8));

        // Active Ethernet card when wired network is connected (standard PC behavior)
        if ("Ethernet".equals(conn)) {
            detailSection.addView(buildNetworkCard(PcIconDrawable.ETHERNET, "Ethernet", "Connected",
                    true, false, () -> launchSetting(Settings.ACTION_SETTINGS)), lm(0, 0, 0, 8));
        }

        wifiListBox = new LinearLayout(ctx);
        wifiListBox.setOrientation(VERTICAL);
        wifiScroller = new ScrollView(ctx);
        wifiScroller.addView(wifiListBox);
        detailSection.addView(wifiScroller, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        renderWifiListOnly();
        triggerWifiScan(ctx, false);

        detailSection.addView(buildActionPillRow(PcIconDrawable.PLUS, "Add network", () -> {
            if (SystemState.supports(ctx, "android.settings.WIFI_ADD_NETWORKS")) {
                launchSetting("android.settings.WIFI_ADD_NETWORKS");
            } else {
                launchSetting(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
            }
        }), lm(0, 6, 0, 0));

        detailSection.addView(buildFooter("See all", () -> launchSetting(Settings.ACTION_WIFI_SETTINGS),
                "Done", this::renderMain), lm(0, 10, 0, 0));
    }

    private void triggerWifiScan(Context ctx, boolean notify) {
        if (!isWifiEnabled(ctx)) return;
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                boolean started = wm.startScan();
                if (notify) {
                    Toast.makeText(ctx, started ? "Scanning for networks…" : "Showing recent scan results",
                            Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Throwable denied) {
            if (notify) Toast.makeText(ctx, "Location/Wi-Fi scan permission required", Toast.LENGTH_SHORT).show();
        }
        renderWifiListOnly();
    }

    private void renderWifiListOnly() {
        if (wifiListBox == null) return;
        Context ctx = getContext();
        wifiListBox.removeAllViews();
        if (!isWifiEnabled(ctx)) {
            wifiListBox.addView(buildEmptyCard(ctx, PcIconDrawable.WIFI_OFF,
                    "Wi-Fi is turned off", "Turn Wi-Fi on to see available networks."));
            setScrollerHeight(wifiScroller, 0);
            return;
        }
        String connectedSsid = SystemState.wifi(ctx);
        java.util.Map<String, android.net.wifi.ScanResult> best = new java.util.LinkedHashMap<>();
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            List<android.net.wifi.ScanResult> results = wm == null ? null : wm.getScanResults();
            if (results != null) {
                for (android.net.wifi.ScanResult sr : results) {
                    String ssid = sr.SSID;
                    if (ssid == null || ssid.trim().isEmpty()) continue;
                    android.net.wifi.ScanResult prev = best.get(ssid);
                    if (prev == null || sr.level > prev.level) best.put(ssid, sr);
                }
            }
        } catch (SecurityException denied) {
            wifiListBox.addView(buildEmptyCard(ctx, PcIconDrawable.WIFI_OFF,
                    "Permission required", "Grant Location & Nearby Wi-Fi devices to list networks."));
            setScrollerHeight(wifiScroller, 0);
            return;
        } catch (Throwable ignored) {}

        if (best.isEmpty()) {
            wifiListBox.addView(buildEmptyCard(ctx, PcIconDrawable.WIFI,
                    "Searching for networks…", "Available Wi-Fi networks will appear here."));
            setScrollerHeight(wifiScroller, 0);
            return;
        }
        List<android.net.wifi.ScanResult> sorted = new java.util.ArrayList<>(best.values());
        sorted.sort((a, b) -> {
            boolean ac = a.SSID.equals(connectedSsid);
            boolean bc = b.SSID.equals(connectedSsid);
            if (ac != bc) return ac ? -1 : 1;
            return Integer.compare(b.level, a.level);
        });
        wifiListBox.addView(sectionLabel(ctx, "Available networks"), lm(4, 2, 0, 6));
        int count = Math.min(12, sorted.size());
        for (int i = 0; i < count; i++) {
            final android.net.wifi.ScanResult sr = sorted.get(i);
            final boolean isCurrent = sr.SSID.equals(connectedSsid);
            String caps = sr.capabilities == null ? "" : sr.capabilities;
            boolean secured = caps.contains("WPA") || caps.contains("WEP") || caps.contains("SAE") || caps.contains("EAP");
            int sig = WifiManager.calculateSignalLevel(sr.level, 4);
            int icon = sig >= 3 ? PcIconDrawable.WIFI : (sig == 2 ? PcIconDrawable.WIFI_BAR_3
                    : (sig == 1 ? PcIconDrawable.WIFI_BAR_2 : PcIconDrawable.WIFI_BAR_1));
            String band = sr.frequency >= 5925 ? "6 GHz" : (sr.frequency >= 4900 ? "5 GHz" : "");
            String sub = isCurrent ? ("Connected" + (band.isEmpty() ? "" : " · " + band))
                    : (band.isEmpty() ? (secured ? "Secured" : "Open") : band + (secured ? " · Secured" : ""));
            wifiListBox.addView(buildNetworkCard(icon, sr.SSID, sub, isCurrent, secured, () -> {
                if (!isCurrent) Toast.makeText(ctx, "Connect to " + sr.SSID + " in Internet panel", Toast.LENGTH_SHORT).show();
                launchSetting(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
            }), lm(0, 0, 0, 5));
        }
        setScrollerHeight(wifiScroller, Math.min(4, count) * 60 + 22);
    }

    private void renderBluetooth() {
        Context ctx = getContext();
        boolean btOn = isBtEnabled();
        int bondedCount = 0;
        BluetoothAdapter adapter = SystemState.adapter(ctx);
        try {
            if (btOn && adapter != null && adapter.getBondedDevices() != null) bondedCount = adapter.getBondedDevices().size();
        } catch (SecurityException ignored) {}
        startBtDiscovery(ctx);
        String sub = btSubtitle(ctx, btOn, bondedCount);

        showDetail("Bluetooth", sub, () -> {
            foundBt.clear();
            startBtDiscovery(ctx);
            renderBluetoothListOnly();
        }, () -> launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS));

        detailSection.addView(buildSwitchCard(btOn ? PcIconDrawable.BLUETOOTH : PcIconDrawable.BLUETOOTH_OFF,
                "Bluetooth", btOn ? "On" : "Off", btOn, () -> toggleBt(ctx)), lm(0, 0, 0, 8));

        btListBox = new LinearLayout(ctx);
        btListBox.setOrientation(VERTICAL);
        btScroller = new ScrollView(ctx);
        btScroller.addView(btListBox);
        detailSection.addView(btScroller, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        renderBluetoothListOnly();

        detailSection.addView(buildActionPillRow(PcIconDrawable.PLUS, "Pair new device",
                () -> launchSetting(SystemState.supports(ctx, "android.settings.BLUETOOTH_PAIRING_SETTINGS")
                        ? "android.settings.BLUETOOTH_PAIRING_SETTINGS" : Settings.ACTION_BLUETOOTH_SETTINGS)), lm(0, 6, 0, 0));

        detailSection.addView(buildFooter("See all", () -> launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS),
                "Done", this::renderMain), lm(0, 10, 0, 0));
    }

    private void startBtDiscovery(Context ctx) {
        if (!isBtEnabled()) { btScanning = false; return; }
        BluetoothAdapter adapter = SystemState.adapter(ctx);
        if (adapter == null) { btScanning = false; return; }
        try {
            if (adapter.isDiscovering()) adapter.cancelDiscovery();
            btScanning = adapter.startDiscovery();
        } catch (SecurityException denied) {
            btScanning = false;
        } catch (Throwable ignored) {
            btScanning = false;
        }
    }

    private void renderBluetoothListOnly() {
        if (btListBox == null) return;
        Context ctx = getContext();
        btListBox.removeAllViews();
        BluetoothAdapter adapter = SystemState.adapter(ctx);
        if (btScanStatusTv != null) {
            int bc = 0;
            try {
                if (adapter != null && isBtEnabled() && adapter.getBondedDevices() != null) bc = adapter.getBondedDevices().size();
            } catch (SecurityException ignored) {}
            btScanStatusTv.setText(btSubtitle(ctx, isBtEnabled(), bc));
        }
        if (adapter == null || !isBtEnabled()) {
            btListBox.addView(buildEmptyCard(ctx, PcIconDrawable.BLUETOOTH_OFF,
                    "Bluetooth is turned off", "Turn Bluetooth on to see saved and nearby devices."));
            setScrollerHeight(btScroller, 0);
            return;
        }
        java.util.Set<String> seenAddrs = new java.util.HashSet<>();
        int rows = 0;
        try {
            java.util.Set<android.bluetooth.BluetoothDevice> bonded = adapter.getBondedDevices();
            if (bonded != null && !bonded.isEmpty()) {
                btListBox.addView(sectionLabel(ctx, "Saved devices"), lm(4, 2, 0, 6));
                for (android.bluetooth.BluetoothDevice dev : bonded) {
                    if (dev.getAddress() != null) seenAddrs.add(dev.getAddress());
                    String name = dev.getName();
                    int btIcon = isAudioDevice(dev) ? PcIconDrawable.HEADPHONES : PcIconDrawable.BLUETOOTH;
                    btListBox.addView(buildNetworkCard(btIcon,
                            (name == null || name.isEmpty()) ? dev.getAddress() : name,
                            "Saved · Manage in Android", false, false,
                            () -> launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS)), lm(0, 0, 0, 5));
                    rows++;
                }
            }
            boolean addedAvailHeader = false;
            for (android.bluetooth.BluetoothDevice dev : foundBt.values()) {
                String addr = dev.getAddress();
                if (addr == null || seenAddrs.contains(addr)) continue;
                seenAddrs.add(addr);
                if (!addedAvailHeader) {
                    btListBox.addView(sectionLabel(ctx, btScanning ? "Available devices · Scanning…" : "Available devices"),
                            lm(4, rows > 0 ? 6 : 2, 0, 6));
                    addedAvailHeader = true;
                }
                String name = dev.getName();
                final String label = (name == null || name.isEmpty()) ? addr : name;
                int bond = dev.getBondState();
                String sub = bond == android.bluetooth.BluetoothDevice.BOND_BONDING
                        ? "Pairing…" : "Tap to pair";
                int btIcon = isAudioDevice(dev) ? PcIconDrawable.HEADPHONES : PcIconDrawable.BLUETOOTH;
                btListBox.addView(buildNetworkCard(btIcon, label, sub, false, false, () -> {
                    stopBtDiscovery();
                    try {
                        boolean ok = dev.createBond();
                        Toast.makeText(ctx, ok ? "Pairing with " + label + "…" : "Open Bluetooth settings to pair",
                                Toast.LENGTH_SHORT).show();
                        if (!ok) launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS);
                    } catch (SecurityException denied) {
                        launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS);
                    }
                }), lm(0, 0, 0, 5));
                rows++;
            }
        } catch (SecurityException denied) {
            btListBox.addView(buildEmptyCard(ctx, PcIconDrawable.BLUETOOTH_OFF,
                    "Permission required", "Grant Bluetooth scan & connect permissions to list devices."));
            setScrollerHeight(btScroller, 0);
            return;
        }
        if (rows == 0) {
            btListBox.addView(buildEmptyCard(ctx, PcIconDrawable.BLUETOOTH,
                    btScanning ? "Looking for nearby devices…" : "No nearby devices found",
                    "Tap Refresh or Pair new device."));
            setScrollerHeight(btScroller, 0);
        } else {
            setScrollerHeight(btScroller, Math.min(4, rows) * 60 + 26);
        }
    }

    private String btSubtitle(Context ctx, boolean btOn, int bondedCount) {
        return !btOn ? "Bluetooth is off"
                : (btScanning ? "Scanning for devices…" : (bondedCount > 0 ? bondedCount + " saved" : "Visible to nearby devices"));
    }

    private boolean isAudioDevice(android.bluetooth.BluetoothDevice dev) {
        try {
            android.bluetooth.BluetoothClass bc = dev.getBluetoothClass();
            return bc != null && bc.getMajorDeviceClass() == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO;
        } catch (SecurityException ignored) { return false; }
    }

    private TextView sectionLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTypeface(PcTheme.font(ctx, 600));
        tv.setTextColor(CC_DIM);
        return tv;
    }

    private LinearLayout buildSwitchCard(int iconType, String title, String sub, boolean checked, Runnable onToggle) {
        Context ctx = getContext();
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 11), PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 11));
        card.setBackground(PcTheme.roundedRect(CC_ICON_CIRCLE, PcTheme.dp(ctx, 24)));

        FrameLayout badge = new FrameLayout(ctx);
        badge.setBackground(PcTheme.roundedRect(checked ? CC_ACTIVE : CC_TILE, PcTheme.dp(ctx, 20)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, checked ? CC_ON_ACTIVE : CC_INK));
        badge.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20), Gravity.CENTER));
        card.addView(badge, new LayoutParams(PcTheme.dp(ctx, 40), PcTheme.dp(ctx, 40)));

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(15f);
        t.setIncludeFontPadding(false);
        t.setTypeface(PcTheme.font(ctx, 600));
        t.setTextColor(CC_INK);
        TextView s = new TextView(ctx);
        s.setText(sub);
        s.setTextSize(12f);
        s.setIncludeFontPadding(false);
        s.setTypeface(PcTheme.font(ctx, 400));
        s.setTextColor(checked ? CC_ACTIVE : CC_DIM);
        col.addView(t);
        LayoutParams stlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        stlp.topMargin = PcTheme.dp(ctx, 2);
        col.addView(s, stlp);
        LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = PcTheme.dp(ctx, 12);
        card.addView(col, clp);

        View sw = buildM3Switch(checked, onToggle);
        card.addView(sw, new LayoutParams(PcTheme.dp(ctx, 50), PcTheme.dp(ctx, 30)));
        card.setOnClickListener(v -> onToggle.run());
        return card;
    }

    private View buildM3Switch(boolean checked, Runnable onToggle) {
        Context ctx = getContext();
        FrameLayout track = new FrameLayout(ctx);
        track.setBackground(PcTheme.roundedRect(
                checked ? CC_ACTIVE : CC_TILE,
                PcTheme.dp(ctx, 16),
                checked ? Color.TRANSPARENT : 0xFF6A8185,
                checked ? 0 : PcTheme.dp(ctx, 2)));
        View thumb = new View(ctx);
        int sizeDp = checked ? 22 : 14;
        thumb.setBackground(PcTheme.roundedRect(checked ? CC_ON_ACTIVE : CC_DIM, PcTheme.dp(ctx, sizeDp / 2f)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                PcTheme.dp(ctx, sizeDp), PcTheme.dp(ctx, sizeDp),
                Gravity.CENTER_VERTICAL | (checked ? Gravity.END : Gravity.START));
        tlp.setMargins(PcTheme.dp(ctx, checked ? 0 : 6), 0, PcTheme.dp(ctx, checked ? 4 : 0), 0);
        track.addView(thumb, tlp);
        track.setOnClickListener(v -> onToggle.run());
        return track;
    }

    private LinearLayout buildNetworkCard(int iconType, String title, String sub, boolean connected,
                                          boolean secured, Runnable onClick) {
        Context ctx = getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10));
        row.setBackground(PcTheme.roundedRect(connected ? CC_ACTIVE : CC_TILE, PcTheme.dp(ctx, 22)));

        FrameLayout badge = new FrameLayout(ctx);
        badge.setBackground(PcTheme.roundedRect(connected ? CC_ACTIVE_ICON_BG : CC_ICON_CIRCLE, PcTheme.dp(ctx, 18)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, connected ? CC_ON_ACTIVE : CC_INK));
        badge.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 19), PcTheme.dp(ctx, 19), Gravity.CENTER));
        row.addView(badge, new LayoutParams(PcTheme.dp(ctx, 36), PcTheme.dp(ctx, 36)));

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setIncludeFontPadding(false);
        t.setTypeface(PcTheme.font(ctx, connected ? 600 : 500));
        t.setTextColor(connected ? CC_ON_ACTIVE : CC_INK);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(ctx);
            s.setText(sub);
            s.setTextSize(11f);
            s.setIncludeFontPadding(false);
            s.setTypeface(PcTheme.font(ctx, 400));
            s.setTextColor(connected ? PcTheme.withAlpha(CC_ON_ACTIVE, 0xCC) : CC_DIM);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams nslp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            nslp.topMargin = PcTheme.dp(ctx, 2);
            col.addView(s, nslp);
        }
        LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = PcTheme.dp(ctx, 10);
        row.addView(col, clp);

        if (secured) {
            ImageView lk = new ImageView(ctx);
            lk.setImageDrawable(new PcIconDrawable(PcIconDrawable.LOCK_FILLED, connected ? CC_ON_ACTIVE : CC_DIM));
            LayoutParams lklp = new LayoutParams(PcTheme.dp(ctx, 15), PcTheme.dp(ctx, 15));
            lklp.leftMargin = PcTheme.dp(ctx, 6);
            row.addView(lk, lklp);
        }
        if (connected) {
            ImageView g = new ImageView(ctx);
            g.setImageDrawable(new PcIconDrawable(PcIconDrawable.SETTINGS_FILLED, CC_ON_ACTIVE));
            LayoutParams glp = new LayoutParams(PcTheme.dp(ctx, 17), PcTheme.dp(ctx, 17));
            glp.leftMargin = PcTheme.dp(ctx, 8);
            row.addView(g, glp);
        }
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    private LinearLayout buildActionPillRow(int iconType, String title, Runnable onClick) {
        Context ctx = getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10));
        row.setBackground(PcTheme.roundedRect(CC_TILE, PcTheme.dp(ctx, 22)));
        FrameLayout badge = new FrameLayout(ctx);
        badge.setBackground(PcTheme.roundedRect(CC_ICON_CIRCLE, PcTheme.dp(ctx, 16)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, CC_INK));
        badge.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 18), Gravity.CENTER));
        row.addView(badge, new LayoutParams(PcTheme.dp(ctx, 32), PcTheme.dp(ctx, 32)));
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setTypeface(PcTheme.font(ctx, 500));
        t.setTextColor(CC_INK);
        LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = PcTheme.dp(ctx, 10);
        row.addView(t, tlp);
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    private LinearLayout buildEmptyCard(Context ctx, int iconType, String title, String desc) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(PcTheme.dp(ctx, 16), PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 16), PcTheme.dp(ctx, 18));
        box.setBackground(PcTheme.roundedRect(CC_TILE, PcTheme.dp(ctx, 22)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, CC_DIM));
        box.addView(iv, new LayoutParams(PcTheme.dp(ctx, 24), PcTheme.dp(ctx, 24)));
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setTypeface(PcTheme.font(ctx, 600));
        t.setTextColor(CC_INK);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.topMargin = PcTheme.dp(ctx, 8);
        box.addView(t, tlp);
        TextView s = new TextView(ctx);
        s.setText(desc);
        s.setTextSize(11.5f);
        s.setGravity(Gravity.CENTER);
        s.setTypeface(PcTheme.font(ctx, 400));
        s.setTextColor(CC_DIM);
        LayoutParams slp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = PcTheme.dp(ctx, 3);
        box.addView(s, slp);
        return box;
    }

    private LinearLayout buildFooter(String leftLabel, Runnable leftAction, String rightLabel, Runnable rightAction) {
        Context ctx = getContext();
        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        if (leftLabel != null && leftAction != null) {
            TextView lbtn = new TextView(ctx);
            lbtn.setText(leftLabel);
            lbtn.setTextSize(13f);
            lbtn.setTypeface(PcTheme.font(ctx, 500));
            lbtn.setTextColor(CC_INK);
            lbtn.setPadding(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 9), PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 9));
            lbtn.setBackground(PcTheme.roundedRect(CC_TILE, PcTheme.dp(ctx, 20)));
            lbtn.setOnClickListener(v -> leftAction.run());
            foot.addView(lbtn);
        }
        foot.addView(new View(ctx), new LayoutParams(0, 1, 1f));
        TextView rbtn = new TextView(ctx);
        rbtn.setText(rightLabel);
        rbtn.setTextSize(13f);
        rbtn.setTypeface(PcTheme.font(ctx, 600));
        rbtn.setTextColor(CC_ON_ACTIVE);
        rbtn.setPadding(PcTheme.dp(ctx, 22), PcTheme.dp(ctx, 9), PcTheme.dp(ctx, 22), PcTheme.dp(ctx, 9));
        rbtn.setBackground(PcTheme.roundedRect(CC_ACTIVE, PcTheme.dp(ctx, 20)));
        rbtn.setOnClickListener(v -> rightAction.run());
        foot.addView(rbtn);
        return foot;
    }

    private FrameLayout smallIconBtn(int iconType, String desc, boolean enabled, Runnable onClick) {
        Context ctx = getContext();
        FrameLayout f = new FrameLayout(ctx);
        int s = PcTheme.dp(ctx, 26);
        f.setLayoutParams(new LayoutParams(s, s));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, enabled ? CC_INK : CC_DISABLED_INK));
        f.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 16), PcTheme.dp(ctx, 16), Gravity.CENTER));
        describe(f, desc);
        if (enabled) f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private TextView subtleNote(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTypeface(PcTheme.font(ctx, 400));
        tv.setTextColor(CC_DIM);
        tv.setPadding(PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 8));
        return tv;
    }

    private void setScrollerHeight(ScrollView sv, int heightDp) {
        if (sv == null) return;
        LayoutParams lp = (LayoutParams) sv.getLayoutParams();
        lp.height = heightDp <= 0 ? LayoutParams.WRAP_CONTENT : PcTheme.dp(getContext(), heightDp);
        sv.setLayoutParams(lp);
    }

    private void showDetail(String titleText, String subtitleText, Runnable onRefresh, Runnable onSettings) {
        if (!"Bluetooth".equals(titleText)) stopBtDiscovery();
        Context ctx = getContext();
        detail = titleText;
        wifiListBox = null;
        btListBox = null;
        btScanStatusTv = null;
        mainSection.setVisibility(GONE);
        detailSection.removeAllViews();
        detailSection.setVisibility(VISIBLE);

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout back = iconBtn(PcIconDrawable.ARROW_BACK, 34, this::renderMain);
        describe(back, "Back");
        head.addView(back);

        LinearLayout titleCol = new LinearLayout(ctx);
        titleCol.setOrientation(VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText(titleText);
        tv.setTextSize(17.5f);
        tv.setIncludeFontPadding(false);
        tv.setTypeface(PcTheme.font(ctx, 600));
        tv.setTextColor(CC_INK);
        titleCol.addView(tv);
        if (subtitleText != null && !subtitleText.isEmpty()) {
            TextView st = new TextView(ctx);
            st.setText(subtitleText);
            st.setTextSize(11.5f);
            st.setIncludeFontPadding(false);
            st.setTypeface(PcTheme.font(ctx, 400));
            st.setTextColor(CC_DIM);
            st.setSingleLine(true);
            st.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams hstlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            hstlp.topMargin = PcTheme.dp(ctx, 2);
            titleCol.addView(st, hstlp);
            if ("Bluetooth".equals(titleText)) btScanStatusTv = st;
        }
        LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = PcTheme.dp(ctx, 8);
        head.addView(titleCol, tlp);

        if (onRefresh != null) {
            FrameLayout rf = iconBtn(PcIconDrawable.REFRESH, 34, onRefresh);
            describe(rf, "Refresh");
            head.addView(rf);
        }
        if (onSettings != null) {
            head.addView(iconBtn(PcIconDrawable.SETTINGS_FILLED, 34, onSettings));
        }
        detailSection.addView(head, lm(0, 0, 0, 12));
    }

    private LinearLayout detailRow(int iconType, String title, String sub, boolean active, Runnable onClick) {
        Context ctx = getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 11), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 11));
        row.setBackground(PcTheme.roundedRect(CC_TILE, PcTheme.dp(ctx, 20)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, active ? CC_ACTIVE : CC_INK));
        row.addView(iv, new LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20)));
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setIncludeFontPadding(false);
        t.setTypeface(PcTheme.font(ctx, 500));
        t.setTextColor(CC_INK);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        TextView s = new TextView(ctx);
        s.setText(sub);
        s.setTextSize(11.5f);
        s.setIncludeFontPadding(false);
        s.setTypeface(PcTheme.font(ctx, 400));
        s.setTextColor(active ? CC_ACTIVE : CC_DIM);
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(t);
        LayoutParams dslp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dslp.topMargin = PcTheme.dp(ctx, 2);
        col.addView(s, dslp);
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
        iv.setImageDrawable(new PcIconDrawable(iconType, CC_INK));
        int is = PcTheme.dp(ctx, 20);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        if (iconType == PcIconDrawable.PENCIL || iconType == PcIconDrawable.EDIT_TILES) describe(f, "Edit tiles");
        if (iconType == PcIconDrawable.SETTINGS_FILLED || iconType == PcIconDrawable.SETTINGS) describe(f, "Settings");
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private FrameLayout circleBtn(int iconType, boolean active, Runnable onClick) {
        Context ctx = getContext();
        FrameLayout f = new FrameLayout(ctx);
        f.setBackground(PcTheme.roundedRect(active ? CC_ACTIVE : CC_TILE, PcTheme.dp(ctx, 16)));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(iconType, active ? CC_ON_ACTIVE : CC_INK));
        int is = PcTheme.dp(ctx, 18);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private boolean isTileOn(Context ctx, String id) {
        switch (id) {
            case "rotate":
                return Settings.System.getInt(ctx.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) != 0;
            case "dark": return !PcConfig.isLightTheme(ctx);
            case "night": return PcConfig.isNightLight(ctx);
            case "dnd":
                try {
                    NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                    return nm != null && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
                } catch (Throwable ignored) { return false; }
            case "saver": return ctx.getSystemService(android.os.PowerManager.class).isPowerSaveMode();
            case "airplane":
                return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
            default:
                return false;
        }
    }

    private void handleTileClick(String id) {
        Context ctx = getContext();
        switch (id) {
            case "rotate":
                try {
                    int cur = Settings.System.getInt(ctx.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                    if (Settings.System.putInt(ctx.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, cur == 0 ? 1 : 0)) {
                        renderMain();
                    } else {
                        launchSetting(Settings.ACTION_DISPLAY_SETTINGS);
                    }
                } catch (SecurityException denied) {
                    launchSetting(Settings.ACTION_DISPLAY_SETTINGS);
                }
                break;
            case "home":
                if (SystemState.supports(ctx, "android.settings.DEVICE_CONTROLS_SETTINGS")) {
                    launchSetting("android.settings.DEVICE_CONTROLS_SETTINGS");
                } else {
                    Toast.makeText(ctx, "No home controls app configured", Toast.LENGTH_SHORT).show();
                }
                break;
            case "dark":
                PcConfig.setLightTheme(ctx, !PcConfig.isLightTheme(ctx));
                renderMain();
                break;
            case "night":
                PcConfig.setNightLight(ctx, !PcConfig.isNightLight(ctx));
                renderMain();
                break;
            case "mic":
            case "video":
                launchSetting(Settings.ACTION_PRIVACY_SETTINGS);
                break;
            case "dnd": toggleDnd(ctx, false); break;
            case "clock":
                host.closePopups();
                launchPkgOrToast(ctx, "com.google.android.deskclock", "com.android.deskclock", "Clock");
                break;
            case "cast": renderCast(); break;
            case "airplane": launchSetting(Settings.ACTION_AIRPLANE_MODE_SETTINGS); break;
            case "hotspot": launchSetting("android.settings.TETHER_SETTINGS"); break;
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
                launchPkgOrToast(ctx, "com.google.android.GoogleCamera", "com.android.camera2", "Camera");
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
        SystemState.settings(getContext(), action);
    }

    private boolean isWifiEnabled(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return wm != null && wm.isWifiEnabled();
        } catch (Throwable ignored) { return false; }
    }

    private void toggleWifi(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null || !wm.setWifiEnabled(!wm.isWifiEnabled())) {
                launchSetting(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
            } else {
                refreshRadios();
            }
        } catch (Throwable ignored) {
            launchSetting(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
        }
    }

    private boolean isBtEnabled() {
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            return ba != null && ba.isEnabled();
        } catch (Throwable ignored) { return false; }
    }

    private void toggleBt(Context ctx) {
        BluetoothAdapter adapter = SystemState.adapter(ctx);
        try {
            if (adapter != null && (adapter.isEnabled() ? adapter.disable() : adapter.enable())) {
                refreshRadios();
                return;
            }
        } catch (SecurityException denied) { /* Android handles the permission and pairing UI. */ }
        launchSetting(Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    private static int tileIcon(String id) {
        switch (id) {
            case "clock": return PcIconDrawable.ALARM_FILLED;
            case "rotate": return PcIconDrawable.ROTATE_BOX;
            case "home": return PcIconDrawable.HOME_FILLED;
            case "note": return PcIconDrawable.NOTES;
            case "record": return PcIconDrawable.SCREEN_CAPTURE;
            case "dnd": return PcIconDrawable.MODES;
            case "cast": return PcIconDrawable.CAST;
            case "airplane": return PcIconDrawable.AIRPLANE;
            case "hotspot": return PcIconDrawable.HOTSPOT;
            case "saver": return PcIconDrawable.BATTERY_SAVER_FILLED;
            case "dark": return PcIconDrawable.DARK_MODE;
            case "qr": return PcIconDrawable.CAMERA;
            case "mic": return PcIconDrawable.MIC;
            case "video": return PcIconDrawable.CAMERA;
            case "calc": return PcIconDrawable.CALC;
            case "night": return PcIconDrawable.NIGHT_LIGHT;
            case "audio": return PcIconDrawable.MUSIC;
            case "style": return PcIconDrawable.WALLPAPER;
            case "calendar": return PcIconDrawable.CALENDAR;
            default: return PcIconDrawable.SETTINGS_FILLED;
        }
    }

    private static String tileLabel(String id) {
        switch (id) {
            case "clock": return "Alarm";
            case "rotate": return "Auto-rotate";
            case "home": return "Device controls";
            case "note": return "Quick note";
            case "record": return "Screen capture";
            case "dnd": return "Modes";
            case "cast": return "Cast";
            case "airplane": return "Airplane mode";
            case "hotspot": return "Hotspot";
            case "saver": return "Battery Saver";
            case "dark": return "Dark theme";
            case "qr": return "Camera";
            case "mic": return "Microphone access";
            case "video": return "Camera access";
            case "calc": return "Calculator";
            case "night": return "Night Light";
            case "audio": return "Sound";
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
