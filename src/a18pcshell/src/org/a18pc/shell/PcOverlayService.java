package org.a18pc.shell;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;

/**
 * Exact clone of Golden Gate Android 18 Desktop Shell:
 * - Mode 0: Standard Android (top 35dp translucent bar + bottom 62dp taskbar)
 * - Mode 1: Single Bar (no top bar; bell + Wi-Fi/battery + stacked clock inside bottom 62dp bar)
 * - Mode 2: Dock (top 36dp menu bar w/ 4-dot menu + File/View/Window/Help + centered floating 62dp pill dock + Auto-hide)
 * - Launchers: Start menu (616dp), Classic Launchpad (full-screen), Modern library (500dp)
 * - Quick Settings (#qs, 346dp, 33dp radius), Notifications (346dp), Universal Search (#spot, 625dp)
 */
public final class PcOverlayService extends Service {
    public static final String ACTION_TOGGLE_START = "org.a18pc.shell.ACTION_TOGGLE_START";
    public static final String ACTION_TOGGLE_CONTROL_CENTER = "org.a18pc.shell.ACTION_TOGGLE_CONTROL_CENTER";
    public static final String ACTION_TOGGLE_NOTIFICATIONS = "org.a18pc.shell.ACTION_TOGGLE_NOTIFICATIONS";
    public static final String ACTION_TOGGLE_SEARCH = "org.a18pc.shell.ACTION_TOGGLE_SEARCH";
    public static final String ACTION_CLOSE_ALL = "org.a18pc.shell.ACTION_CLOSE_ALL";
    public static final String ACTION_REBUILD = "org.a18pc.shell.ACTION_REBUILD";

    private static final String CHANNEL_ID = "a18pc_shell_fg";

    private static PcOverlayService sInstance;

    private WindowManager wm;
    private final IdentityHashMap<View, WindowManager> viewWms = new IdentityHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View topBarView;
    private View bottomBarView;
    private View revealHotspotView;
    private View scrimView;
    private View startView;
    private View controlCenterView;
    private View notifView;
    private View searchView;
    private boolean dockTemporarilyShown = false;

    private TextView timeTv;
    private TextView dateTv;
    private TextView batTv;
    private TextView dockAppTv;
    private View bellDot;
    private LinearLayout statusPill;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateTray();
            handler.postDelayed(this, 30_000L);
        }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (PcConfig.ACTION_CONFIG_CHANGED.equals(a)) {
                closePopups();
                rebuildBars();
            } else if (PcNotificationListenerService.ACTION_NOTIFICATIONS_UPDATED.equals(a)) {
                updateTray();
                if (notifView instanceof NotificationsPanelView) {
                    ((NotificationsPanelView) notifView).refresh();
                }
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        startForegroundSafe();

        IntentFilter f = new IntentFilter();
        f.addAction(PcConfig.ACTION_CONFIG_CHANGED);
        f.addAction(PcNotificationListenerService.ACTION_NOTIFICATIONS_UPDATED);
        registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);

        rebuildBars();
        handler.postDelayed(clockTick, 30_000L);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Settings.canDrawOverlays(this) && !PcAccessibilityService.isConnected()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_TOGGLE_START.equals(action)) toggleStart();
        else if (ACTION_TOGGLE_CONTROL_CENTER.equals(action)) toggleControlCenter();
        else if (ACTION_TOGGLE_NOTIFICATIONS.equals(action)) toggleNotifications();
        else if (ACTION_TOGGLE_SEARCH.equals(action)) toggleSearch();
        else if (ACTION_CLOSE_ALL.equals(action)) closePopups();
        else if (ACTION_REBUILD.equals(action)) { closePopups(); rebuildBars(); }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (sInstance == this) sInstance = null;
        handler.removeCallbacks(clockTick);
        try { unregisterReceiver(receiver); } catch (Throwable ignored) {}
        closePopups();
        removeBars();
    }

    public static void notifyActiveAppChanged() {
        PcOverlayService svc = sInstance;
        if (svc == null) return;
        svc.handler.post(() -> {
            if (svc.dockAppTv != null) svc.dockAppTv.setText(PcAccessibilityService.activeAppLabel());
        });
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void removeBars() {
        removeViewSafe(topBarView); topBarView = null;
        removeViewSafe(bottomBarView); bottomBarView = null;
        removeViewSafe(revealHotspotView); revealHotspotView = null;
        timeTv = null; dateTv = null; batTv = null; dockAppTv = null; bellDot = null; statusPill = null;
    }

    private void startForegroundSafe() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, getString(R.string.notification_channel_name),
                        NotificationManager.IMPORTANCE_MIN);
                nm.createNotificationChannel(ch);
            }
            Notification n = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle(getString(R.string.app_name))
                    .setContentText(getString(R.string.notification_running))
                    .setSmallIcon(android.R.drawable.sym_def_app_icon)
                    .setOngoing(true)
                    .build();
            startForeground(1018, n);
        } catch (Throwable ignored) {}
    }

    private void rebuildBars() {
        removeBars();
        if (!Settings.canDrawOverlays(this) && !PcAccessibilityService.isConnected()) return;
        if (!PcConfig.getBool(this, PcConfig.KEY_OVERLAY_BARS_ENABLED, true)) return;

        int mode = PcConfig.getBarMode(this);
        PcTheme theme = PcTheme.of(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();

        // TOP BAR
        if (mode == PcConfig.MODE_STANDARD) {
            buildStandardTopBar(theme);
        } else if (mode == PcConfig.MODE_DOCK) {
            buildDockMenuBar(theme);
        }

        // BOTTOM BAR (Taskbar or Floating Dock)
        boolean dock = (mode == PcConfig.MODE_DOCK);
        boolean autoHide = dock && PcConfig.isDockAutoHide(this) && !dockTemporarilyShown;
        if (autoHide) {
            buildDockRevealHotspot(theme);
        } else {
            buildBottomBar(theme, mode, dm);
        }
        updateTray();
    }

    private void buildStandardTopBar(PcTheme theme) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(PcTheme.dp(this, 13), 0, PcTheme.dp(this, 13), 0);
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x44000314, 0x00000314}));

        // Left: time + date pill (opens Calendar)
        LinearLayout dt = new LinearLayout(this);
        dt.setOrientation(LinearLayout.HORIZONTAL);
        dt.setGravity(Gravity.CENTER_VERTICAL);
        dt.setPadding(PcTheme.dp(this, 8), 0, PcTheme.dp(this, 8), 0);
        dt.setMinimumHeight(PcTheme.dp(this, 27));
        timeTv = trayText(13.5f, 600, 0xFFFFFFFF);
        dateTv = trayText(13.5f, 600, 0xFFFFFFFF);
        dt.addView(timeTv);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = PcTheme.dp(this, 9);
        dt.addView(dateTv, dlp);
        dt.setOnClickListener(v -> launchPkg("com.google.android.calendar", "com.android.calendar"));
        top.addView(dt);

        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // Right: Desktop tools + Bell + Status (Wi-Fi + Battery pill)
        top.addView(trayIconBtn(PcIconDrawable.DESKTOP_TOOLS, 0xFFFFFFFF, 33, 27, this::showDesktopToolsMenu));
        top.addView(buildBellBtn(0xFFFFFFFF, 33, 27));
        top.addView(buildStatusPill(theme, 0xFFFFFFFF, false));

        topBarView = top;
        addViewSafe(topBarView, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                PcTheme.dp(this, 35), Gravity.TOP | Gravity.START, 0, 0, false));
    }

    private void buildDockMenuBar(PcTheme theme) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(HORIZONTAL_SAFE);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(PcTheme.dp(this, 13), 0, PcTheme.dp(this, 13), 0);
        top.setBackgroundColor(theme.taskBg);

        // Left: 4-dot Desktop menu icon + bold active label + File / View / Window / Help
        FrameLayout menuBtn = new FrameLayout(this);
        ImageView miv = new ImageView(this);
        miv.setImageDrawable(new GoogleStartIconDrawable());
        menuBtn.addView(miv, new FrameLayout.LayoutParams(PcTheme.dp(this, 20), PcTheme.dp(this, 20), Gravity.CENTER));
        menuBtn.setOnClickListener(this::showDockDesktopMenu);
        top.addView(menuBtn, new LinearLayout.LayoutParams(PcTheme.dp(this, 30), PcTheme.dp(this, 28)));

        TextView appName = trayText(13, 600, theme.ink);
        appName.setText(PcAccessibilityService.activeAppLabel());
        appName.setPadding(PcTheme.dp(this, 8), 0, PcTheme.dp(this, 12), 0);
        dockAppTv = appName;
        top.addView(appName);

        addMenuLabel(top, "File", theme.ink, this::showFileMenu);
        addMenuLabel(top, "View", theme.ink, this::showViewMenu);
        addMenuLabel(top, "Window", theme.ink, this::showWindowMenu);
        addMenuLabel(top, "Help", theme.ink, this::showHelpMenu);

        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // Right: Search + Bell + Status + Date/Time
        top.addView(trayIconBtn(PcIconDrawable.SEARCH, theme.ink, 30, 27, v -> toggleSearch()));
        top.addView(buildBellBtn(theme.ink, 30, 27));
        top.addView(buildStatusPill(theme, theme.ink, false));

        LinearLayout dt = new LinearLayout(this);
        dt.setOrientation(LinearLayout.HORIZONTAL);
        dt.setGravity(Gravity.CENTER_VERTICAL);
        dt.setPadding(PcTheme.dp(this, 8), 0, PcTheme.dp(this, 4), 0);
        dateTv = trayText(12.5f, 500, theme.ink);
        timeTv = trayText(12.5f, 600, theme.ink);
        dt.addView(dateTv);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = PcTheme.dp(this, 8);
        dt.addView(timeTv, tlp);
        dt.setOnClickListener(v -> launchPkg("com.google.android.calendar", "com.android.calendar"));
        top.addView(dt);

        topBarView = top;
        addViewSafe(topBarView, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                PcTheme.dp(this, 36), Gravity.TOP | Gravity.START, 0, 0, false));
    }

    private static final int HORIZONTAL_SAFE = LinearLayout.HORIZONTAL;

    private void addMenuLabel(LinearLayout parent, String text, int color, View.OnClickListener l) {
        TextView tv = trayText(13, 400, color);
        tv.setText(text);
        tv.setPadding(PcTheme.dp(this, 9), PcTheme.dp(this, 4), PcTheme.dp(this, 9), PcTheme.dp(this, 4));
        tv.setOnClickListener(l);
        parent.addView(tv);
    }

    private void buildBottomBar(PcTheme theme, int mode, DisplayMetrics dm) {
        boolean dock = (mode == PcConfig.MODE_DOCK);
        boolean single = (mode == PcConfig.MODE_SINGLE_BAR);
        float scale = PcConfig.getTaskbarScale(this);
        int barH = Math.round(PcTheme.dp(this, 62) * scale);
        int iconS = Math.round(PcTheme.dp(this, 43) * scale);
        int gap = PcTheme.dp(this, dock ? 10 : 12);

        LinearLayout bot = new LinearLayout(this);
        bot.setOrientation(LinearLayout.HORIZONTAL);
        bot.setGravity(Gravity.CENTER_VERTICAL);
        bot.setPadding(PcTheme.dp(this, dock ? 14 : 12), 0, PcTheme.dp(this, dock ? 14 : 12), 0);
        bot.setBackground(PcTheme.roundedRect(theme.taskBg,
                dock ? PcTheme.dp(this, 24) : 0f,
                dock ? 0x1AFFFFFF : Color.TRANSPARENT, dock ? PcTheme.dp(this, 1) : 0));
        if (dock && !PcConfig.isSoftpipe()) bot.setElevation(PcTheme.dp(this, 10));

        if (!dock) bot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // 1. White circular Start button with exact 4-dot Google Start mark!
        FrameLayout startBtn = new FrameLayout(this);
        boolean startOpen = (startView != null);
        startBtn.setBackground(PcTheme.roundedRect(0xFFFFFFFF, iconS / 2f,
                startOpen ? theme.accent : 0x3330477F, PcTheme.dp(this, startOpen ? 2.5f : 1f)));
        ImageView siv = new ImageView(this);
        siv.setImageDrawable(new GoogleStartIconDrawable());
        int sis = Math.round(iconS * 0.64f);
        startBtn.addView(siv, new FrameLayout.LayoutParams(sis, sis, Gravity.CENTER));
        startBtn.setOnClickListener(v -> toggleStart());
        bot.addView(startBtn, barIconLp(iconS, 0));

        // 2. Universal Search key circle
        FrameLayout findBtn = new FrameLayout(this);
        findBtn.setBackground(PcTheme.roundedRect(theme.keyBg, iconS / 2f));
        ImageView fiv = new ImageView(this);
        fiv.setImageDrawable(new PcIconDrawable(PcIconDrawable.SEARCH, theme.keyInk));
        int fis = Math.round(iconS * 0.50f);
        findBtn.addView(fiv, new FrameLayout.LayoutParams(fis, fis, Gravity.CENTER));
        findBtn.setOnClickListener(v -> toggleSearch());
        bot.addView(findBtn, barIconLp(iconS, gap));

        // 3. Pinned real Android apps
        List<AppIcon> apps = loadTaskbarApps();
        for (AppIcon ai : apps) {
            FrameLayout wrap = new FrameLayout(this);
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(ai.icon);
            wrap.addView(iv, new FrameLayout.LayoutParams(iconS, iconS, Gravity.CENTER));
            wrap.setOnClickListener(v -> {
                closePopups();
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage(ai.pkg);
                    if (i != null) launchFreeform(this, i);
                } catch (Throwable ignored) {}
            });
            bot.addView(wrap, barIconLp(iconS, gap));
        }

        // 4. Desktop & taskbar Monitor button
        FrameLayout modeBtn = new FrameLayout(this);
        ImageView moiv = new ImageView(this);
        moiv.setImageDrawable(new PcIconDrawable(PcIconDrawable.MONITOR, theme.ink));
        int mis = Math.round(iconS * 0.52f);
        modeBtn.addView(moiv, new FrameLayout.LayoutParams(mis, mis, Gravity.CENTER));
        modeBtn.setOnClickListener(v -> {
            closePopups();
            Intent i = new Intent(this, DesktopSettingsActivity.class);
            i.putExtra("page", "desktop");
            launchFreeform(this, i);
        });
        bot.addView(modeBtn, barIconLp(iconS, gap));

        if (!dock) {
            bot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        }

        // Single Bar: embed Bell + Status pill + stacked clock on bottom-right!
        if (single) {
            LinearLayout tray = new LinearLayout(this);
            tray.setOrientation(LinearLayout.HORIZONTAL);
            tray.setGravity(Gravity.CENTER_VERTICAL);
            tray.addView(buildBellBtn(theme.ink, 30, 32));
            tray.addView(buildStatusPill(theme, theme.ink, false));

            LinearLayout dt = new LinearLayout(this);
            dt.setOrientation(LinearLayout.VERTICAL);
            dt.setGravity(Gravity.CENTER);
            dt.setPadding(PcTheme.dp(this, 10), 0, PcTheme.dp(this, 6), 0);
            timeTv = trayText(12, 600, theme.ink);
            dateTv = trayText(11, 500, theme.dim);
            dt.addView(timeTv);
            dt.addView(dateTv);
            dt.setOnClickListener(v -> launchPkg("com.google.android.calendar", "com.android.calendar"));
            tray.addView(dt);
            bot.addView(tray);
        }

        int dockCount = 3 + apps.size(); // Start + Search + pinned apps + Monitor
        int explicitDockW = Math.min(dm.widthPixels - PcTheme.dp(this, 32),
                dockCount * iconS + (dockCount - 1) * gap + PcTheme.dp(this, 28));
        int barW = dock ? explicitDockW : WindowManager.LayoutParams.MATCH_PARENT;
        int bottomGap = dock ? PcTheme.dp(this, 11) : 0;
        bottomBarView = bot;
        addViewSafe(bottomBarView, overlayParams(barW, barH,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, bottomGap, false));
    }

    private void buildDockRevealHotspot(PcTheme theme) {
        FrameLayout edge = new FrameLayout(this);
        View pill = new View(this);
        pill.setBackground(PcTheme.roundedRect(0xCCFFFFFF, PcTheme.dp(this, 2)));
        edge.addView(pill, new FrameLayout.LayoutParams(
                PcTheme.dp(this, 104), PcTheme.dp(this, 4), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        edge.setOnClickListener(v -> {
            dockTemporarilyShown = true;
            rebuildBars();
            handler.postDelayed(() -> {
                if (startView == null && controlCenterView == null && notifView == null && searchView == null) {
                    dockTemporarilyShown = false;
                    rebuildBars();
                }
            }, 6000L);
        });
        revealHotspotView = edge;
        addViewSafe(revealHotspotView, overlayParams(PcTheme.dp(this, 260), PcTheme.dp(this, 15),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 2, false));
    }

    private LinearLayout buildStatusPill(PcTheme theme, int fg, boolean selected) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(PcTheme.dp(this, 9), PcTheme.dp(this, 3), PcTheme.dp(this, 9), PcTheme.dp(this, 3));
        pill.setMinimumHeight(PcTheme.dp(this, 27));
        int bg = selected ? theme.accent : PcTheme.withAlpha(fg, 0x16);
        int textC = selected ? theme.onAccent : fg;
        pill.setBackground(PcTheme.roundedRect(bg, PcTheme.dp(this, 40)));

        ImageView wifi = new ImageView(this);
        wifi.setImageDrawable(new PcIconDrawable(PcIconDrawable.WIFI, textC));
        pill.addView(wifi, new LinearLayout.LayoutParams(PcTheme.dp(this, 17), PcTheme.dp(this, 17)));

        // Crisp battery pill matching Golden Gate (.battery)
        LinearLayout batWrap = new LinearLayout(this);
        batWrap.setOrientation(LinearLayout.HORIZONTAL);
        batWrap.setGravity(Gravity.CENTER_VERTICAL);
        batTv = new TextView(this);
        batTv.setTextSize(10.5f);
        batTv.setTypeface(PcTheme.font(this, 600));
        batTv.setTextColor(0xFF111728);
        batTv.setPadding(PcTheme.dp(this, 5), PcTheme.dp(this, 1), PcTheme.dp(this, 5), PcTheme.dp(this, 1));
        batTv.setBackground(PcTheme.roundedRect(0xFFFFFFFF, PcTheme.dp(this, 4)));
        batWrap.addView(batTv);
        View nub = new View(this);
        nub.setBackground(PcTheme.roundedRect(PcTheme.withAlpha(textC, 0x99), PcTheme.dp(this, 1)));
        LinearLayout.LayoutParams nubLp = new LinearLayout.LayoutParams(PcTheme.dp(this, 2), PcTheme.dp(this, 6));
        nubLp.leftMargin = PcTheme.dp(this, 1);
        batWrap.addView(nub, nubLp);

        LinearLayout.LayoutParams bwLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bwLp.leftMargin = PcTheme.dp(this, 6);
        pill.addView(batWrap, bwLp);

        pill.setOnClickListener(v -> toggleControlCenter());
        statusPill = pill;
        return pill;
    }

    private FrameLayout buildBellBtn(int color, int wDp, int hDp) {
        FrameLayout f = new FrameLayout(this);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new PcIconDrawable(PcIconDrawable.BELL, color));
        int is = PcTheme.dp(this, 18);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        bellDot = new View(this);
        bellDot.setBackground(PcTheme.roundedRect(0xFFFFDCA1, PcTheme.dp(this, 3)));
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                PcTheme.dp(this, 6), PcTheme.dp(this, 6), Gravity.TOP | Gravity.END);
        dlp.setMargins(0, PcTheme.dp(this, 4), PcTheme.dp(this, 6), 0);
        f.addView(bellDot, dlp);
        f.setOnClickListener(v -> toggleNotifications());
        f.setLayoutParams(new LinearLayout.LayoutParams(PcTheme.dp(this, wDp), PcTheme.dp(this, hDp)));
        return f;
    }

    private FrameLayout trayIconBtn(int icon, int color, int wDp, int hDp, View.OnClickListener l) {
        FrameLayout f = new FrameLayout(this);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new PcIconDrawable(icon, color));
        int is = PcTheme.dp(this, 18);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setOnClickListener(l);
        f.setLayoutParams(new LinearLayout.LayoutParams(PcTheme.dp(this, wDp), PcTheme.dp(this, hDp)));
        return f;
    }

    private void updateTray() {
        Date now = new Date();
        if (timeTv != null) timeTv.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
        if (dateTv != null) dateTv.setText(new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now));
        if (batTv != null) {
            try {
                BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
                int pct = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : 86;
                batTv.setText((pct > 0 ? pct : 86) + "");
            } catch (Throwable ignored) { batTv.setText("86"); }
        }
        if (bellDot != null) {
            bellDot.setVisibility(PcNotificationListenerService.getActive().isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void toggleStart() {
        if (startView != null) { closePopups(); return; }
        closePopups();
        int style = PcConfig.getLauncherStyle(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int mode = PcConfig.getBarMode(this);
        int above = PcTheme.dp(this, mode == PcConfig.MODE_DOCK ? 85 : 74);

        StartMenuView sm = new StartMenuView(this, new StartMenuView.Host() {
            @Override public void closePopups() { PcOverlayService.this.closePopups(); }
            @Override public void openControlCenter() { toggleControlCenter(); }
            @Override public void requestPowerAction(String action) { performAction(action); }
        });

        if (style == PcConfig.LAUNCHER_CLASSIC) {
            startView = sm;
            addViewSafe(startView, overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT, Gravity.CENTER, 0, 0, true));
        } else if (style == PcConfig.LAUNCHER_MODERN) {
            ensureScrim();
            int w = Math.min(PcTheme.dp(this, 500), dm.widthPixels - PcTheme.dp(this, 24));
            int h = Math.min(PcTheme.dp(this, 575), dm.heightPixels - above - PcTheme.dp(this, 48));
            startView = sm;
            addViewSafe(startView, overlayParams(w, h, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, above, true));
        } else {
            ensureScrim();
            int w = Math.min(PcTheme.dp(this, 616), dm.widthPixels - PcTheme.dp(this, 24));
            int h = Math.min(PcTheme.dp(this, 548), Math.max(PcTheme.dp(this, 460), Math.round(dm.heightPixels * 0.77f)));
            startView = sm;
            addViewSafe(startView, overlayParams(w, h, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, above, true));
        }
    }

    private void toggleControlCenter() {
        if (controlCenterView != null) { closePopups(); return; }
        closePopups();
        ensureScrim();
        int mode = PcConfig.getBarMode(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = Math.min(PcTheme.dp(this, 346), dm.widthPixels - PcTheme.dp(this, 24));
        int grav = mode == PcConfig.MODE_SINGLE_BAR ? (Gravity.BOTTOM | Gravity.END) : (Gravity.TOP | Gravity.END);
        int yOff = mode == PcConfig.MODE_SINGLE_BAR ? PcTheme.dp(this, 74) : PcTheme.dp(this, 39);

        ControlCenterView cc = new ControlCenterView(this, new ControlCenterView.Host() {
            @Override public void closePopups() { PcOverlayService.this.closePopups(); }
            @Override public void refreshAll() { rebuildBars(); }
            @Override public void requestPowerAction(String action) { performAction(action); }
        });
        controlCenterView = cc;
        addViewSafe(controlCenterView, overlayParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                grav, PcTheme.dp(this, 15), yOff, true));
    }

    private void toggleNotifications() {
        if (notifView != null) { closePopups(); return; }
        closePopups();
        ensureScrim();
        int mode = PcConfig.getBarMode(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = Math.min(PcTheme.dp(this, 346), dm.widthPixels - PcTheme.dp(this, 24));
        int grav = mode == PcConfig.MODE_SINGLE_BAR ? (Gravity.BOTTOM | Gravity.END) : (Gravity.TOP | Gravity.END);
        int yOff = mode == PcConfig.MODE_SINGLE_BAR ? PcTheme.dp(this, 74) : PcTheme.dp(this, 39);

        NotificationsPanelView nv = new NotificationsPanelView(this, this::closePopups);
        notifView = nv;
        addViewSafe(notifView, overlayParams(w, Math.min(PcTheme.dp(this, 360), Math.round(dm.heightPixels * 0.56f)),
                grav, PcTheme.dp(this, 15), yOff, true));
    }

    private void toggleSearch() {
        if (searchView != null) { closePopups(); return; }
        closePopups();
        ensureScrim();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = Math.min(PcTheme.dp(this, 625), Math.round(dm.widthPixels * 0.94f));
        UniversalSearchView us = new UniversalSearchView(this, this::closePopups);
        searchView = us;
        addViewSafe(searchView, overlayParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, Math.max(PcTheme.dp(this, 36), Math.round(dm.heightPixels * 0.14f)), true));
    }

    private void showDesktopToolsMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Desktop & taskbar");
        pm.getMenu().add(0, 2, 1, "Universal search");
        pm.getMenu().add(0, 3, 2, "Wallpaper & style");
        pm.getMenu().add(0, 4, 3, PcConfig.isHideWidgets(this) ? "Show widgets" : "Hide widgets");
        pm.getMenu().add(0, 5, 4, PcConfig.isHideShortcuts(this) ? "Show shortcuts" : "Hide shortcuts");
        pm.getMenu().add(0, 6, 5, "Show desktop");
        pm.getMenu().add(0, 7, 6, "Settings");
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: openSettingsPage("desktop"); break;
                case 2: toggleSearch(); break;
                case 3: openSettingsPage("wallpaper"); break;
                case 4:
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_WIDGETS, !PcConfig.isHideWidgets(this));
                    PcConfig.notifyChanged(this);
                    break;
                case 5:
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_SHORTCUTS, !PcConfig.isHideShortcuts(this));
                    PcConfig.notifyChanged(this);
                    break;
                case 6: performAction("home"); break;
                case 7: openSettingsPage("main"); break;
            }
            return true;
        });
        pm.show();
    }

    private void showDockDesktopMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Desktop & taskbar");
        pm.getMenu().add(0, 2, 1, "Settings");
        pm.getMenu().add(0, 3, 2, "Lock desktop");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) openSettingsPage("desktop");
            else if (it.getItemId() == 2) openSettingsPage("main");
            else performAction("lock");
            return true;
        });
        pm.show();
    }

    private void showFileMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Open Files");
        pm.getMenu().add(0, 2, 1, "Open notes");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) launchPkg("com.google.android.documentsui", "com.android.documentsui");
            else launchPkg("com.google.android.keep", "");
            return true;
        });
        pm.show();
    }

    private void showViewMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Wallpaper & style");
        pm.getMenu().add(0, 2, 1, PcConfig.isLightTheme(this) ? "Dark theme" : "Light theme");
        pm.getMenu().add(0, 3, 2, PcConfig.isDockAutoHide(this) ? "Show Dock always" : "Auto-hide Dock");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) openSettingsPage("wallpaper");
            else if (it.getItemId() == 2) { PcConfig.setLightTheme(this, !PcConfig.isLightTheme(this)); rebuildBars(); }
            else { PcConfig.putBool(this, PcConfig.KEY_DOCK_AUTOHIDE, !PcConfig.isDockAutoHide(this)); dockTemporarilyShown = false; rebuildBars(); }
            return true;
        });
        pm.show();
    }

    private void showWindowMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Show desktop");
        pm.getMenu().add(0, 2, 1, "Overview");
        pm.getMenu().add(0, 3, 2, "Settings");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) performAction("home");
            else if (it.getItemId() == 2) performAction("recents");
            else openSettingsPage("main");
            return true;
        });
        pm.show();
    }

    private void showHelpMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "About desktop");
        pm.getMenu().add(0, 2, 1, "Search");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) launchFreeform(this, new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
            else toggleSearch();
            return true;
        });
        pm.show();
    }

    private void openSettingsPage(String page) {
        closePopups();
        Intent i = new Intent(this, DesktopSettingsActivity.class);
        i.putExtra("page", page);
        launchFreeform(this, i);
    }

    private void ensureScrim() {
        if (scrimView != null) return;
        View s = new View(this);
        s.setBackgroundColor(searchView != null ? 0x6B02091A : 0x01000000);
        s.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                closePopups();
                return true;
            }
            return false;
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                activeWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        scrimView = s;
        addViewSafe(scrimView, lp);
    }

    private void removeScrim() { removeViewSafe(scrimView); scrimView = null; }

    private void closePopups() {
        removeViewSafe(startView); startView = null;
        removeViewSafe(controlCenterView); controlCenterView = null;
        removeViewSafe(notifView); notifView = null;
        removeViewSafe(searchView); searchView = null;
        removeScrim();
    }

    private WindowManager activeWm() {
        PcAccessibilityService a11y = PcAccessibilityService.instance();
        if (a11y != null) {
            WindowManager awm = (WindowManager) a11y.getSystemService(Context.WINDOW_SERVICE);
            if (awm != null) return awm;
        }
        return wm;
    }

    private int activeWindowType() {
        return PcAccessibilityService.instance() != null
                ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    }

    private void addViewSafe(View v, WindowManager.LayoutParams lp) {
        WindowManager target = activeWm();
        if (target == null || v == null) return;
        try {
            target.addView(v, lp);
            viewWms.put(v, target);
        } catch (Throwable t) {
            if (target != wm && wm != null) {
                try {
                    lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
                    wm.addView(v, lp);
                    viewWms.put(v, wm);
                } catch (Throwable ignored) {}
            }
        }
    }

    private void removeViewSafe(View v) {
        if (v == null) return;
        WindowManager owner = viewWms.remove(v);
        if (owner == null) owner = wm;
        if (owner != null) {
            try { owner.removeView(v); } catch (Throwable ignored) {}
        }
    }

    private WindowManager.LayoutParams overlayParams(int w, int h, int grav, int x, int y, boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        if (!focusable) flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h, activeWindowType(), flags, PixelFormat.TRANSLUCENT);
        lp.gravity = grav;
        lp.x = x;
        lp.y = y;
        return lp;
    }

    private void performAction(String action) {
        switch (action) {
            case "back": PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_BACK); break;
            case "home":
                if (!PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_HOME)) {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_HOME);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
                break;
            case "recents": PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_RECENTS); break;
            case "lock": PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN); break;
            case "screenshot": PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT); break;
            case "restart":
                try {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    if (pm != null) pm.reboot(null);
                } catch (SecurityException se) {
                    PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG);
                }
                break;
            case "power": PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG); break;
        }
    }

    private void launchPkg(String p1, String p2) {
        closePopups();
        try {
            PackageManager pm = getPackageManager();
            Intent i = pm.getLaunchIntentForPackage(p1);
            if (i == null && !p2.isEmpty()) i = pm.getLaunchIntentForPackage(p2);
            if (i != null) launchFreeform(this, i);
        } catch (Throwable ignored) {}
    }

    private List<AppIcon> loadTaskbarApps() {
        List<AppIcon> out = new ArrayList<>();
        PackageManager pm = getPackageManager();
        List<String> pkgs = PcConfig.getPinnedApps(this);
        if (pkgs.isEmpty()) {
            String[] defaults = {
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
            for (String p : defaults) pkgs.add(p);
        }
        for (String pkg : pkgs) {
            if (out.size() >= 10) break;
            try {
                if (pm.getLaunchIntentForPackage(pkg) == null) continue;
                out.add(new AppIcon(pkg, pm.getApplicationIcon(pkg)));
            } catch (Throwable ignored) {}
        }
        if (out.isEmpty()) {
            Intent main = new Intent(Intent.ACTION_MAIN);
            main.addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
                if (out.size() >= 8) break;
                if (ri.activityInfo != null) out.add(new AppIcon(ri.activityInfo.packageName, ri.loadIcon(pm)));
            }
        }
        return out;
    }

    private static int sCascadeIdx = 0;

    public static void launchFreeform(Context ctx, Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int winW = Math.min(dm.widthPixels - PcTheme.dp(ctx, 120),
                    Math.max(PcTheme.dp(ctx, 560), Math.round(dm.widthPixels * 0.68f)));
            int winH = Math.min(dm.heightPixels - PcTheme.dp(ctx, 130),
                    Math.max(PcTheme.dp(ctx, 420), Math.round(dm.heightPixels * 0.72f)));
            int step = PcTheme.dp(ctx, 28) * (sCascadeIdx++ % 4);
            int left = Math.max(PcTheme.dp(ctx, 24), (dm.widthPixels - winW) / 2 - PcTheme.dp(ctx, 24) + step);
            int top = Math.max(PcTheme.dp(ctx, 44), (dm.heightPixels - winH) / 2 - PcTheme.dp(ctx, 16) + step);
            ActivityOptions opts = ActivityOptions.makeBasic();
            opts.setLaunchBounds(new Rect(left, top, left + winW, top + winH));
            try {
                opts.getClass().getMethod("setLaunchWindowingMode", int.class).invoke(opts, 5);
            } catch (Throwable ignored) {}
            ctx.startActivity(intent, opts.toBundle());
        } catch (Throwable t) {
            ctx.startActivity(intent);
        }
    }

    private TextView trayText(float sp, int weight, int color) {
        TextView tv = new TextView(this);
        tv.setTextSize(sp);
        tv.setTypeface(PcTheme.font(this, weight));
        tv.setTextColor(color);
        return tv;
    }

    private LinearLayout.LayoutParams barIconLp(int size, int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.leftMargin = leftMargin;
        return lp;
    }

    private static final class AppIcon {
        final String pkg;
        final Drawable icon;
        AppIcon(String pkg, Drawable icon) { this.pkg = pkg; this.icon = icon; }
    }
}
