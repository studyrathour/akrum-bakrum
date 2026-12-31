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
    public static final String ACTION_MODE_STOCK = "org.a18pc.shell.ACTION_MODE_STOCK";
    public static final String ACTION_MODE_CUSTOM = "org.a18pc.shell.ACTION_MODE_CUSTOM";

    private static final String CHANNEL_ID = "a18pc_shell_fg";

    private static PcOverlayService sInstance;
    // Always keep bars and popups permanently hosted in WindowManager so opening
    // or closing apps never destroys, flashes, or refreshes the taskbar or top bar.
    static void attachDesktop(FrameLayout root) {
        // Intentionally no-op: bars stay mounted in WindowManager across app transitions.
    }

    static void detachDesktop(FrameLayout root) {
        // Intentionally no-op: bars stay mounted in WindowManager across app transitions.
    }

    private WindowManager wm;
    private final IdentityHashMap<View, WindowManager> viewWms = new IdentityHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final AppCatalog catalog = new AppCatalog();
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            refreshCatalog();
        }
    };

    private void refreshCatalog() {
        catalog.refresh(this, () -> {
            if (bottomBarView == null) rebuildBars();
            else refreshTaskbarSlots();
            if (startView instanceof StartMenuView) ((StartMenuView) startView).updateApps(catalog);
            if (searchView instanceof UniversalSearchView) ((UniversalSearchView) searchView).updateApps(catalog);
        });
    }

    private View topBarView;
    private View bottomBarView;
    private View revealHotspotView;
    private View scrimView;
    private View startView;
    private View controlCenterView;
    private View notifView;
    private View searchView;
    private LinearLayout navGroup;
    private View navSpacer;
    private LinearLayout barIconsGroup;
    private boolean dockTemporarilyShown = false;
    private boolean barsCollapsed;

    private TaskTracker.Snapshot lastTasks = new TaskTracker.Snapshot("", true);
    private final java.util.Map<String, View> barDots = new java.util.HashMap<>();
    private final java.util.List<String> renderedBarKey = new ArrayList<>();

    private final Runnable taskTick = new Runnable() {
        @Override public void run() {
            TaskTracker.Snapshot snap = TaskTracker.poll(PcOverlayService.this);
            if (!snap.sameAs(lastTasks)) {
                lastTasks = snap;
                applyTaskState();
            }
            handler.postDelayed(this, 1200L);
        }
    };

    private TextView timeTv;
    private TextView dateTv;
    private TextView batTv;
    private View batteryPill;
    private ImageView networkIcon;
    private ImageView volumeIcon;
    private int networkTint;
    private final android.net.ConnectivityManager.NetworkCallback connectivity = new android.net.ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(android.net.Network n, android.net.NetworkCapabilities caps) { updateConnection(); }
        @Override public void onLost(android.net.Network n) { updateConnection(); }
    };

    private void updateConnection() {
        handler.post(() -> {
            updateTray();
            if (controlCenterView instanceof ControlCenterView) ((ControlCenterView) controlCenterView).refreshRadios();
        });
    }

    private TextView dockAppTv;
    private View bellDot;
    private LinearLayout statusPill;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateTray();
            handler.postDelayed(this, 30_000L);
        }
    };

    private int lastBarConfigKey;

    private boolean shouldShowBarNavButtons() {
        return !lastTasks.onDesktop && PcConfig.getNavMode(this) == 0;
    }

    private int barConfigKey() {
        return java.util.Objects.hash(
                PcConfig.getBarMode(this),
                PcConfig.isLightTheme(this),
                PcConfig.getPalette(this),
                PcConfig.getTaskbarScale(this),
                PcConfig.isDockAutoHide(this),
                PcConfig.getLauncherStyle(this),
                PcConfig.getNavMode(this));
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(a)) {
                updateTray();
            } else if (PcConfig.ACTION_CONFIG_CHANGED.equals(a)) {
                int key = barConfigKey();
                if (key != lastBarConfigKey || bottomBarView == null) {
                    lastBarConfigKey = key;
                    closePopups();
                    rebuildBars();
                } else {
                    refreshTaskbarSlots();
                }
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
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(PcConfig.ACTION_CONFIG_CHANGED);
        getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(connectivity);
        f.addAction(PcNotificationListenerService.ACTION_NOTIFICATIONS_UPDATED);
        registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);

        IntentFilter changes = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);
        changes.addDataScheme("package");
        registerReceiver(packages, changes, Context.RECEIVER_NOT_EXPORTED);
        lastTasks = TaskTracker.poll(this);
        refreshCatalog();
        rebuildBars();
        geminiTrigger = new GeminiAssistantTrigger(this);
        geminiTrigger.start();
        handler.postDelayed(clockTick, 30_000L);
        handler.postDelayed(taskTick, 1200L);
    }

    private GeminiAssistantTrigger geminiTrigger;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_TOGGLE_START.equals(action)) toggleStart();
        else if (ACTION_TOGGLE_CONTROL_CENTER.equals(action)) toggleControlCenter();
        else if (ACTION_TOGGLE_NOTIFICATIONS.equals(action)) toggleNotifications();
        else if (ACTION_TOGGLE_SEARCH.equals(action)) toggleSearch();
        else if (ACTION_CLOSE_ALL.equals(action)) closePopups();
        else if (ACTION_REBUILD.equals(action)) { closePopups(); rebuildBars(); }
        else if (ACTION_MODE_STOCK.equals(action)) {
            PcConfig.putBool(this, PcConfig.KEY_OVERLAY_BARS_ENABLED, false);
            closePopups();
            removeBars();
            updateForegroundNotification(true);
        } else if (ACTION_MODE_CUSTOM.equals(action)) {
            PcConfig.putBool(this, PcConfig.KEY_OVERLAY_BARS_ENABLED, true);
            closePopups();
            updateForegroundNotification(false);
            rebuildBars();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (geminiTrigger != null) geminiTrigger.stop();
        if (sInstance == this) sInstance = null;
        handler.removeCallbacksAndMessages(null);
        getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(connectivity);
        try { unregisterReceiver(packages); } catch (Throwable ignored) {}
        catalog.close();
        try { unregisterReceiver(receiver); } catch (Throwable ignored) {}
        closePopups();
        removeBars();
    }

    public static void notifyActiveAppChanged() {
        PcOverlayService svc = sInstance;
        if (svc == null) return;
        svc.handler.post(() -> {
            if (svc.dockAppTv != null) svc.dockAppTv.setText(PcAccessibilityService.activeAppLabel());
            TaskTracker.Snapshot snap = TaskTracker.poll(svc);
            if (!snap.sameAs(svc.lastTasks)) {
                svc.lastTasks = snap;
                svc.applyTaskState();
            }
        });
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void removeBars() {
        removeViewSafe(topBarView); topBarView = null;
        removeViewSafe(bottomBarView); bottomBarView = null;
        removeViewSafe(revealHotspotView); revealHotspotView = null;
        timeTv = null; dateTv = null; batTv = null; dockAppTv = null; bellDot = null; statusPill = null; volumeIcon = null;
        navGroup = null; navSpacer = null; barIconsGroup = null;
        barDots.clear(); renderedBarKey.clear();
    }

    private Notification buildForegroundNotification(boolean stock) {
        Intent switchIntent = new Intent(this, ModeChooserActivity.class);
        switchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                this, 0, switchIntent, android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(stock ? "Stock Mode (Google Pixel OS)" : getString(R.string.app_name))
                .setContentText(stock ? "Tap to switch back to Customized Mode" : "Tap to switch OS mode")
                .setSmallIcon(android.R.drawable.sym_def_app_icon)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void updateForegroundNotification(boolean stock) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(1018, buildForegroundNotification(stock));
        } catch (Throwable ignored) {}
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
            startForeground(1018, buildForegroundNotification(PcConfig.isStockMode(this)));
        } catch (Throwable ignored) {}
    }

    private void rebuildBars() {
        lastBarConfigKey = barConfigKey();
        removeBars();
        if (!catalog.ready || (!Settings.canDrawOverlays(this) && !PcAccessibilityService.isConnected())) return;
        if (!PcConfig.getBool(this, PcConfig.KEY_OVERLAY_BARS_ENABLED, true)) return;

        int mode = PcConfig.getBarMode(this);
        PcTheme theme = PcTheme.of(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();

        if (lastTasks.onDesktop) barsCollapsed = false;
        if (barsCollapsed) {
            View reveal = navigationButton(PcIconDrawable.CHEVRON_DOWN, "Show desktop bars", theme, v -> {
                barsCollapsed = false;
                rebuildBars();
            });
            reveal.setRotation(180);
            reveal.setBackground(PcTheme.roundedRect(theme.taskBg, PcTheme.dp(this, 10)));
            revealHotspotView = reveal;
            addViewSafe(reveal, overlayParams(PcTheme.dp(this, 38), PcTheme.dp(this, 22),
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, false));
            return;
        }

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
        top.addView(trayIconBtn(PcIconDrawable.MONITOR, 0xFFFFFFFF, 33, 27, this::showDesktopToolsMenu));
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

    private View navigationButton(int icon, String description, PcTheme theme, View.OnClickListener click) {
        View view = trayIconBtn(icon, theme.ink, 36, 40, click);
        view.setContentDescription(description);
        view.setTooltipText(description);
        return view;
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

        // Always keep Back / Desktop / Hide buttons mounted; toggle visibility in-place (zero bar rebuild!)
        navGroup = new LinearLayout(this);
        navGroup.setOrientation(LinearLayout.HORIZONTAL);
        navGroup.setGravity(Gravity.CENTER_VERTICAL);
        navGroup.addView(navigationButton(PcIconDrawable.NAV_BACK, "Back", theme, v -> {
            if (scrimView != null || startView != null) closePopups();
            else performAction("back");
        }));
        navGroup.addView(navigationButton(PcIconDrawable.HOME_ICON, "Show desktop", theme, v -> {
            closePopups();
            performAction("home");
        }));
        navGroup.addView(navigationButton(PcIconDrawable.CHEVRON_DOWN, "Hide desktop bars", theme, v -> {
            closePopups();
            barsCollapsed = true;
            rebuildBars();
        }));
        navGroup.setVisibility(shouldShowBarNavButtons() ? View.VISIBLE : View.GONE);
        bot.addView(navGroup);

        if (!dock) bot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        // 1. White circular Start button with exact 4-dot Google Start mark
        FrameLayout startBtn = new FrameLayout(this);
        boolean startOpen = (startView != null);
        startBtn.setBackground(PcTheme.roundedRect(0xFFFFFFFF, iconS / 2f,
                startOpen ? theme.accent : 0x3330477F, PcTheme.dp(this, startOpen ? 2.5f : 1f)));
        ImageView siv = new ImageView(this);
        siv.setImageDrawable(new GoogleStartIconDrawable());
        int sis = Math.round(iconS * 0.64f);
        startBtn.addView(siv, new FrameLayout.LayoutParams(sis, sis, Gravity.CENTER));
        startBtn.setContentDescription("Start");
        startBtn.setOnClickListener(v -> toggleStart());
        bot.addView(startBtn, barIconLp(iconS, 0));

        // 2. Universal Search key circle (Pixel-Search.svg)
        FrameLayout findBtn = new FrameLayout(this);
        findBtn.setBackground(PcTheme.roundedRect(theme.keyBg, iconS / 2f));
        ImageView fiv = new ImageView(this);
        fiv.setImageDrawable(new PixelSearchIconDrawable());
        int fis = Math.round(iconS * 0.56f);
        findBtn.addView(fiv, new FrameLayout.LayoutParams(fis, fis, Gravity.CENTER));
        findBtn.setContentDescription("Search");
        findBtn.setOnClickListener(v -> toggleSearch());
        bot.addView(findBtn, barIconLp(iconS, gap));

        // 3. Dynamic container for pinned + unpinned running/minimized apps
        barIconsGroup = new LinearLayout(this);
        barIconsGroup.setOrientation(LinearLayout.HORIZONTAL);
        barIconsGroup.setGravity(Gravity.CENTER_VERTICAL);
        bot.addView(barIconsGroup, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        // 4. Desktop & taskbar Monitor button
        FrameLayout modeBtn = new FrameLayout(this);
        ImageView moiv = new ImageView(this);
        moiv.setImageDrawable(new PcIconDrawable(PcIconDrawable.MONITOR, theme.ink));
        int mis = Math.round(iconS * 0.52f);
        modeBtn.addView(moiv, new FrameLayout.LayoutParams(mis, mis, Gravity.CENTER));
        modeBtn.setTooltipText("Desktop & taskbar");
        modeBtn.setOnClickListener(v -> {
            closePopups();
            Intent i = new Intent(this, DesktopSettingsActivity.class);
            i.putExtra("page", "desktop");
            launchFreeform(this, i);
        });
        bot.addView(modeBtn, barIconLp(iconS, gap));

        if (!dock) {
            bot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            navSpacer = new View(this);
            navSpacer.setVisibility(shouldShowBarNavButtons() ? View.VISIBLE : View.GONE);
            bot.addView(navSpacer, new LinearLayout.LayoutParams(PcTheme.dp(this, 108), 1));
        }

        // Single Bar: embed Bell + Status pill + stacked clock on bottom-right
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

        bottomBarView = bot;
        int barW = dock ? WindowManager.LayoutParams.WRAP_CONTENT : WindowManager.LayoutParams.MATCH_PARENT;
        int bottomGap = dock ? PcTheme.dp(this, 11) : 0;
        addViewSafe(bottomBarView, overlayParams(barW, barH,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, bottomGap, false));
        refreshTaskbarSlots();
    }

    private void applyTaskState() {
        if (lastTasks.onDesktop && barsCollapsed) {
            barsCollapsed = false;
            rebuildBars();
            return;
        }
        boolean navChanged = false;
        if (navGroup != null) {
            int want = shouldShowBarNavButtons() ? View.VISIBLE : View.GONE;
            if (navGroup.getVisibility() != want) {
                navGroup.setVisibility(want);
                if (navSpacer != null) navSpacer.setVisibility(want);
                navChanged = true;
            }
        }
        if (dockAppTv != null) {
            String lbl = lastTasks.onDesktop ? "Desktop" : resolveLabel(lastTasks.topPkg);
            if (!lbl.equals(dockAppTv.getText().toString())) dockAppTv.setText(lbl);
        }
        if (barIconsGroup == null) return;

        // Compare the actual displayed (catalog-resolved & width-capped) slots
        int mode = PcConfig.getBarMode(this);
        boolean dock = (mode == PcConfig.MODE_DOCK);
        boolean single = (mode == PcConfig.MODE_SINGLE_BAR);
        float scale = PcConfig.getTaskbarScale(this);
        int iconS = Math.round(PcTheme.dp(this, 43) * scale);
        int gap = PcTheme.dp(this, dock ? 10 : 12);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int navWidth = PcTheme.dp(this, 108);
        int reserved = PcTheme.dp(this, single ? 246 : (dock ? 60 : 24)) + navWidth;
        int maxApps = Math.max(1, (dm.widthPixels - reserved + gap) / (iconS + gap) - 3);

        List<AppCatalog.App> pinnedApps = loadTaskbarApps();
        List<String> pinnedPkgs = new ArrayList<>();
        for (AppCatalog.App a : pinnedApps) pinnedPkgs.add(a.pkg);
        List<AppCatalog.App> extraApps = new ArrayList<>();
        for (String pkg : TaskTracker.unpinnedRunningPkgs(lastTasks, pinnedPkgs)) {
            AppCatalog.App found = findCatalogApp(pkg);
            if (found != null) extraApps.add(found);
        }
        if (pinnedApps.size() > maxApps) pinnedApps = pinnedApps.subList(0, maxApps);
        int remain = Math.max(0, maxApps - pinnedApps.size());
        if (extraApps.size() > remain) extraApps = extraApps.subList(0, remain);

        List<String> nextKey = new ArrayList<>();
        for (AppCatalog.App a : pinnedApps) nextKey.add(a.pkg);
        if (!extraApps.isEmpty()) {
            nextKey.add("|");
            for (AppCatalog.App a : extraApps) nextKey.add(a.pkg);
        }
        if ((dock && navChanged) || !nextKey.equals(renderedBarKey)) {
            refreshTaskbarSlots();
            return;
        }
        updateRunningDots();
    }

    private void refreshTaskbarSlots() {
        if (barIconsGroup == null) return;
        PcTheme theme = PcTheme.of(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int mode = PcConfig.getBarMode(this);
        boolean dock = (mode == PcConfig.MODE_DOCK);
        boolean single = (mode == PcConfig.MODE_SINGLE_BAR);
        float scale = PcConfig.getTaskbarScale(this);
        int iconS = Math.round(PcTheme.dp(this, 43) * scale);
        int barH = Math.round(PcTheme.dp(this, 62) * scale);
        int gap = PcTheme.dp(this, dock ? 10 : 12);

        List<AppCatalog.App> pinnedApps = loadTaskbarApps();
        List<String> pinnedPkgs = new ArrayList<>();
        for (AppCatalog.App a : pinnedApps) pinnedPkgs.add(a.pkg);
        List<String> unpinnedRunning = TaskTracker.unpinnedRunningPkgs(lastTasks, pinnedPkgs);
        List<AppCatalog.App> extraApps = new ArrayList<>();
        for (String pkg : unpinnedRunning) {
            AppCatalog.App found = findCatalogApp(pkg);
            if (found != null) extraApps.add(found);
        }

        int navWidth = PcTheme.dp(this, 108);
        int reserved = PcTheme.dp(this, single ? 246 : (dock ? 60 : 24)) + navWidth;
        int maxApps = Math.max(1, (dm.widthPixels - reserved + gap) / (iconS + gap) - 3);
        if (pinnedApps.size() > maxApps) pinnedApps = pinnedApps.subList(0, maxApps);
        int remain = Math.max(0, maxApps - pinnedApps.size());
        if (extraApps.size() > remain) extraApps = extraApps.subList(0, remain);

        barIconsGroup.removeAllViews();
        barDots.clear();
        renderedBarKey.clear();

        final List<AppCatalog.App> pinnedFinal = new ArrayList<>(pinnedApps);
        for (int i = 0; i < pinnedFinal.size(); i++) {
            final AppCatalog.App ai = pinnedFinal.get(i);
            final int slotIdx = i;
            View slot = buildTaskbarIconSlot(ai, true, slotIdx, pinnedFinal.size(), iconS, barH, theme);
            barIconsGroup.addView(slot, barSlotLp(iconS, barH, gap));
            renderedBarKey.add(ai.pkg);
        }

        if (!extraApps.isEmpty()) {
            View div = new View(this);
            div.setBackgroundColor(PcTheme.withAlpha(theme.ink, 0x33));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(PcTheme.dp(this, 1), Math.round(barH * 0.48f));
            dlp.leftMargin = gap;
            dlp.gravity = Gravity.CENTER_VERTICAL;
            barIconsGroup.addView(div, dlp);
            renderedBarKey.add("|");

            for (AppCatalog.App ai : extraApps) {
                View slot = buildTaskbarIconSlot(ai, false, -1, 0, iconS, barH, theme);
                barIconsGroup.addView(slot, barSlotLp(iconS, barH, gap));
                renderedBarKey.add(ai.pkg);
            }
        }
        updateRunningDots();

        if (dock && bottomBarView != null && bottomBarView.getLayoutParams() instanceof WindowManager.LayoutParams) {
            int totalSlots = 3 + pinnedFinal.size() + extraApps.size();
            int navExtra = shouldShowBarNavButtons() ? navWidth : 0;
            int divExtra = extraApps.isEmpty() ? 0 : (PcTheme.dp(this, 1) + gap);
            int explicitDockW = Math.min(dm.widthPixels - PcTheme.dp(this, 24),
                    navExtra + totalSlots * iconS + (totalSlots - 1) * gap + divExtra + PcTheme.dp(this, 32));
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) bottomBarView.getLayoutParams();
            if (lp.width != explicitDockW) {
                lp.width = explicitDockW;
                WindowManager owner = viewWms.get(bottomBarView);
                if (owner != null) {
                    try { owner.updateViewLayout(bottomBarView, lp); } catch (Throwable ignored) {}
                }
            }
        }
    }

    private View buildTaskbarIconSlot(AppCatalog.App ai, boolean pinned, int idx, int pinnedCount,
                                      int iconS, int barH, PcTheme theme) {
        float scale = PcConfig.getTaskbarScale(this);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(iconS, barH));
        wrap.setContentDescription(ai.label);
        wrap.setTooltipText(ai.label);

        int drawS = Math.round(PcTheme.dp(this, 39) * scale);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(ai.newIcon(this));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(drawS, drawS, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        ilp.topMargin = Math.max(PcTheme.dp(this, 4), (barH - drawS - PcTheme.dp(this, 11)) / 2);
        wrap.addView(iv, ilp);

        // Running / focused indicator pill cleanly below the icon inside barH
        View dot = new View(this);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                PcTheme.dp(this, 6), PcTheme.dp(this, 4), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dlp.bottomMargin = PcTheme.dp(this, 4);
        wrap.addView(dot, dlp);
        barDots.put(ai.pkg, dot);

        wrap.setOnClickListener(v -> handleTaskbarClick(ai));
        wrap.setOnLongClickListener(v -> {
            showTaskbarMenu(v, ai, pinned, idx, pinnedCount);
            return true;
        });
        wrap.setOnGenericMotionListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS
                    && ev.getActionButton() == MotionEvent.BUTTON_SECONDARY) {
                showTaskbarMenu(v, ai, pinned, idx, pinnedCount);
                return true;
            }
            return false;
        });
        if (pinned) {
            wrap.setOnDragListener((v, ev) -> {
                if (ev.getAction() == android.view.DragEvent.ACTION_DROP) {
                    android.content.ClipData cd = ev.getClipData();
                    if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                        String draggedPkg = cd.getItemAt(0).getText().toString();
                        if (!draggedPkg.equals(ai.pkg)) {
                            PcConfig.movePinnedApp(this, draggedPkg, idx);
                        }
                    }
                    v.setAlpha(1f);
                    return true;
                } else if (ev.getAction() == android.view.DragEvent.ACTION_DRAG_ENTERED) {
                    v.setAlpha(0.6f);
                } else if (ev.getAction() == android.view.DragEvent.ACTION_DRAG_EXITED
                        || ev.getAction() == android.view.DragEvent.ACTION_DRAG_ENDED) {
                    v.setAlpha(1f);
                }
                return true;
            });
            iv.setOnTouchListener(new View.OnTouchListener() {
                float downX;
                boolean started;
                @Override public boolean onTouch(View v, MotionEvent ev) {
                    if (ev.getButtonState() == MotionEvent.BUTTON_SECONDARY) return false;
                    int a = ev.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        downX = ev.getRawX();
                        started = false;
                    } else if (a == MotionEvent.ACTION_MOVE && !started && Math.abs(ev.getRawX() - downX) > PcTheme.dp(PcOverlayService.this, 16)) {
                        started = true;
                        android.content.ClipData clip = android.content.ClipData.newPlainText("a18pc_pin", ai.pkg);
                        wrap.startDragAndDrop(clip, new View.DragShadowBuilder(iv), ai.pkg, 0);
                        return true;
                    }
                    return false;
                }
            });
        }
        return wrap;
    }

    private void updateRunningDots() {
        PcTheme theme = PcTheme.of(this);
        for (java.util.Map.Entry<String, View> e : barDots.entrySet()) {
            View dot = e.getValue();
            TaskTracker.Entry te = lastTasks.byPkg.get(e.getKey());
            if (te == null) {
                dot.setVisibility(View.INVISIBLE);
            } else {
                dot.setVisibility(View.VISIBLE);
                int wDp = te.focused ? 20 : 6;
                int c = te.focused ? theme.accent : PcTheme.withAlpha(theme.ink, 0xE6);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dot.getLayoutParams();
                int targetW = PcTheme.dp(this, wDp);
                if (lp.width != targetW) {
                    lp.width = targetW;
                    dot.setLayoutParams(lp);
                }
                dot.setBackground(PcTheme.roundedRect(c, PcTheme.dp(this, 2)));
            }
        }
    }

    private void handleTaskbarClick(AppCatalog.App ai) {
        closePopups();
        TaskTracker.Entry te = lastTasks.byPkg.get(ai.pkg);
        if (te != null) {
            if (te.focused) {
                performAction("home");
            } else if (!TaskTracker.restoreTask(this, te.taskId)) {
                launchApp(this, ai.intent);
            }
            return;
        }
        launchApp(this, ai.intent);
    }

    private void showTaskbarMenu(View anchor, AppCatalog.App ai, boolean pinned, int idx, int pinnedCount) {
        PopupMenu pm = new PopupMenu(this, anchor);
        TaskTracker.Entry te = lastTasks.byPkg.get(ai.pkg);
        if (te != null) {
            pm.getMenu().add(0, 1, 0, te.focused ? "Minimize" : "Restore window");
        } else {
            pm.getMenu().add(0, 1, 0, "Open");
        }
        if (pinned) {
            if (idx > 0) pm.getMenu().add(0, 2, 1, "Move left");
            if (idx < pinnedCount - 1) pm.getMenu().add(0, 3, 2, "Move right");
            pm.getMenu().add(0, 4, 3, "Unpin from taskbar");
        } else {
            pm.getMenu().add(0, 4, 3, "Pin to taskbar");
        }
        pm.getMenu().add(0, 5, 4, "Add shortcut to desktop");
        pm.getMenu().add(0, 6, 5, "App info");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: handleTaskbarClick(ai); break;
                case 2: PcConfig.movePinnedApp(this, ai.pkg, idx - 1); break;
                case 3: PcConfig.movePinnedApp(this, ai.pkg, idx + 1); break;
                case 4: PcConfig.togglePinnedApp(this, ai.pkg); break;
                case 5:
                    boolean added = PcConfig.addDesktopShortcut(this, ai.pkg);
                    Toast.makeText(this, added ? "Added to desktop" : "Already on desktop", Toast.LENGTH_SHORT).show();
                    break;
                case 6: launchApp(this, TaskTracker.appInfoIntent(ai.pkg)); break;
            }
            return true;
        });
        pm.show();
    }

    private AppCatalog.App findCatalogApp(String pkg) {
        for (AppCatalog.App app : catalog.apps) {
            if (pkg.equals(app.pkg)) return app;
        }
        return null;
    }

    private String resolveLabel(String pkg) {
        if (pkg == null || pkg.isEmpty()) return "Desktop";
        AppCatalog.App a = findCatalogApp(pkg);
        if (a != null) return a.label;
        try {
            PackageManager pm = getPackageManager();
            CharSequence l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (l != null && l.length() > 0) return l.toString();
        } catch (Throwable ignored) {}
        return PcAccessibilityService.activeAppLabel();
    }

    private void buildDockRevealHotspot(PcTheme theme) {
        FrameLayout edge = new FrameLayout(this);
        View pill = new View(this);
        pill.setBackground(PcTheme.roundedRect(0xCCFFFFFF, PcTheme.dp(this, 2)));
        edge.addView(pill, new FrameLayout.LayoutParams(
                PcTheme.dp(this, 104), PcTheme.dp(this, 4), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        edge.setOnHoverListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) view.performClick();
            return false;
        });
        edge.setOnClickListener(v -> {
            dockTemporarilyShown = true;
            rebuildBars();
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!dockTemporarilyShown) return;
                    if (startView != null || controlCenterView != null || notifView != null || searchView != null) {
                        handler.postDelayed(this, 6000L);
                        return;
                    }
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

        pill.setContentDescription("Quick Settings");
        pill.setMinimumWidth(PcTheme.dp(this, 48));
        ImageView wifi = new ImageView(this);
        networkIcon = wifi;
        networkTint = textC;
        wifi.setImageDrawable(new PcIconDrawable(PcIconDrawable.WIFI, textC));
        pill.addView(wifi, new LinearLayout.LayoutParams(PcTheme.dp(this, 17), PcTheme.dp(this, 17)));

        ImageView vol = new ImageView(this);
        volumeIcon = vol;
        vol.setImageDrawable(new PcIconDrawable(PcIconDrawable.SPEAKER, textC));
        LinearLayout.LayoutParams volLp = new LinearLayout.LayoutParams(PcTheme.dp(this, 15), PcTheme.dp(this, 15));
        volLp.leftMargin = PcTheme.dp(this, 6);
        pill.addView(vol, volLp);

        // Crisp battery pill matching Golden Gate (.battery)
        LinearLayout batWrap = new LinearLayout(this);
        batteryPill = batWrap;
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
        f.setContentDescription("Notifications");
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
            Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            boolean present = level >= 0 && scale > 0 && battery.getBooleanExtra(BatteryManager.EXTRA_PRESENT, false);
            batteryPill.setVisibility(present ? View.VISIBLE : View.GONE);
            if (present) batTv.setText(Integer.toString(Math.round(level * 100f / scale)));
            String connection = SystemState.connection(this);
            int netGlyph = "Ethernet".equals(connection) ? PcIconDrawable.ETHERNET
                    : ("Offline".equals(connection) ? PcIconDrawable.WIFI_OFF : PcIconDrawable.WIFI);
            networkIcon.setImageDrawable(new PcIconDrawable(netGlyph, networkTint));
            networkIcon.setAlpha("Offline".equals(connection) ? 0.55f : 1f);
            int volPct = -1;
            if (volumeIcon != null) {
                try {
                    android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
                    if (am != null) {
                        int cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
                        int max = Math.max(1, am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC));
                        volPct = Math.round(cur * 100f / max);
                        volumeIcon.setImageDrawable(new PcIconDrawable(cur > 0 ? PcIconDrawable.SPEAKER : PcIconDrawable.SPEAKER_OFF, networkTint));
                        volumeIcon.setAlpha(cur > 0 ? 1f : 0.6f);
                    }
                } catch (Throwable ignored) {}
            }
            String tip = connection
                    + (volPct >= 0 ? " · Vol " + volPct + "%" : "")
                    + (present ? " · " + batTv.getText() + "%" : "")
                    + " · Quick Settings";
            statusPill.setTooltipText(tip);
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

        StartMenuView sm = new StartMenuView(this, catalog, new StartMenuView.Host() {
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
        int w = Math.min(PcTheme.dp(this, 376), dm.widthPixels - PcTheme.dp(this, 24));
        int grav = mode == PcConfig.MODE_SINGLE_BAR ? (Gravity.BOTTOM | Gravity.END) : (Gravity.TOP | Gravity.END);
        int yOff = mode == PcConfig.MODE_SINGLE_BAR ? PcTheme.dp(this, 72) : PcTheme.dp(this, 40);

        ControlCenterView cc = new ControlCenterView(this, new ControlCenterView.Host() {
            @Override public void closePopups() { PcOverlayService.this.closePopups(); }
            @Override public void requestPowerAction(String action) { performAction(action); }
        });
        controlCenterView = cc;
        addViewSafe(controlCenterView, overlayParams(w, WindowManager.LayoutParams.WRAP_CONTENT,
                grav, PcTheme.dp(this, 16), yOff, true));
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
        UniversalSearchView us = new UniversalSearchView(this, catalog, this::closePopups);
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
        if (getPackageManager().getLaunchIntentForPackage("com.google.android.keep") != null)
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
        if ("main".equals(page)) { launchApp(this, new Intent(Settings.ACTION_SETTINGS)); return; }
        Intent i = new Intent(this, DesktopSettingsActivity.class);
        i.putExtra("page", page);
        launchFreeform(this, i);
    }

    private void ensureScrim() {
        if (scrimView != null) return;
        View s = new View(this);
        s.setBackgroundColor(Color.TRANSPARENT);
        s.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                closePopups();
                return true;
            }
            return false;
        });
        // Dismiss outside taps without intercepting either bar or passing taps to apps.
        int top = topBarView == null ? 0 : topBarView.getHeight();
        int bottom = bottomBarView == null ? 0 : bottomBarView.getHeight();
        if (PcConfig.getBarMode(this) == PcConfig.MODE_DOCK) bottom += PcTheme.dp(this, 11);
        int height = getResources().getDisplayMetrics().heightPixels - top - bottom;
        WindowManager.LayoutParams lp = overlayParams(WindowManager.LayoutParams.MATCH_PARENT,
                Math.max(1, height), Gravity.TOP, 0, top, false);
        lp.flags &= ~WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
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
        if ((lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
            v.setFocusableInTouchMode(true);
            v.setOnKeyListener((view, key, event) -> {
                if (key != android.view.KeyEvent.KEYCODE_ESCAPE && key != android.view.KeyEvent.KEYCODE_BACK) return false;
                if (event.getAction() == android.view.KeyEvent.ACTION_UP) closePopups();
                return true;
            });
        }
        try {
            target.addView(v, lp);
            viewWms.put(v, target);
        } catch (Throwable t) {
            android.util.Log.w("PcShell", "Overlay attach failed", t);
            if (target != wm && wm != null) {
                try {
                    lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
                    wm.addView(v, lp);
                    viewWms.put(v, wm);
                } catch (RuntimeException e) { android.util.Log.e("PcShell", "Fallback overlay failed", e); }
            }
        }
    }

    private void removeViewSafe(View v) {
        if (v == null) return;
        if (v.getParent() instanceof FrameLayout) {
            ((FrameLayout) v.getParent()).removeView(v);
            return;
        }
        WindowManager owner = viewWms.remove(v);
        if (owner == null) owner = wm;
        if (owner != null) {
            try { owner.removeView(v); } catch (Throwable ignored) {}
        }
    }

    private WindowManager.LayoutParams overlayParams(int w, int h, int grav, int x, int y, boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if (!PcConfig.isSoftpipe()) flags |= WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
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
            case "back": globalAction(AccessibilityService.GLOBAL_ACTION_BACK); break;
            case "home":
                if (!PcAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_HOME)) {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_HOME);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
                break;
            case "recents": globalAction(AccessibilityService.GLOBAL_ACTION_RECENTS); break;
            case "lock": globalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN); break;
            case "screenshot": handler.postDelayed(() -> globalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT), 250); break;
            case "power": globalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG); break;
        }
    }

    private void globalAction(int action) {
        if (!PcAccessibilityService.perform(action)) {
            Toast.makeText(this, "Action unavailable. Check Desktop accessibility access.", Toast.LENGTH_SHORT).show();
            if (!PcAccessibilityService.isConnected()) SystemState.settings(this, Settings.ACTION_ACCESSIBILITY_SETTINGS);
        }
    }

    private void launchPkg(String p1, String p2) {
        closePopups();
        try {
            PackageManager pm = getPackageManager();
            Intent i = pm.getLaunchIntentForPackage(p1);
            if (i == null && !p2.isEmpty()) i = pm.getLaunchIntentForPackage(p2);
            if (i != null) { launchApp(this, i); return; }
        } catch (RuntimeException e) { android.util.Log.w("PcShell", "Cannot resolve " + p1, e); }
        Toast.makeText(this, "App unavailable", Toast.LENGTH_SHORT).show();
    }

    private List<AppCatalog.App> loadTaskbarApps() {
        List<AppCatalog.App> out = new ArrayList<>();
        List<String> pkgs = PcConfig.getPinnedApps(this);
        for (String pkg : pkgs) {
            if (out.size() >= 12) break;
            for (AppCatalog.App app : catalog.apps) {
                if (pkg.equals(app.pkg)) {
                    out.add(app);
                    break;
                }
            }
        }
        return out;
    }

    private static int sCascadeIdx = 0;

    public static void launchFreeform(Context ctx, Intent intent) {
        launchApp(ctx, intent);
    }

    private static ActivityOptions launchOptions(Context ctx) {
        ActivityOptions options = PcConfig.isSoftpipe()
                ? ActivityOptions.makeCustomAnimation(ctx, 0, 0)
                : ActivityOptions.makeBasic();
        if (!ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) return options;
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int usableHeight = dm.heightPixels - PcTheme.dp(ctx, 130);
        int usableWidth = dm.widthPixels - PcTheme.dp(ctx, 48);
        if (usableHeight < PcTheme.dp(ctx, 360) || usableWidth < PcTheme.dp(ctx, 560)) return options;
        int w = Math.min(usableWidth, Math.max(PcTheme.dp(ctx, 560), Math.round(dm.widthPixels * .68f)));
        int h = Math.min(usableHeight, Math.max(PcTheme.dp(ctx, 420), Math.round(dm.heightPixels * .72f)));
        int step = PcTheme.dp(ctx, 24) * (sCascadeIdx++ % 4);
        int x = Math.min(usableWidth - w, (usableWidth - w) / 3 + step) + PcTheme.dp(ctx, 24);
        int y = Math.min(usableHeight - h, (usableHeight - h) / 3 + step) + PcTheme.dp(ctx, 42);
        options.setLaunchBounds(new Rect(x, y, x + w, y + h));
        // The PC system image supports freeform but ignores bounds alone for some apps.
        try {
            ActivityOptions.class.getMethod("setLaunchWindowingMode", int.class).invoke(options, 5);
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            android.util.Log.d("PcShell", "Using public launch bounds");
        }
        return options;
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

    private LinearLayout.LayoutParams barSlotLp(int w, int h, int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.leftMargin = leftMargin;
        return lp;
    }

    static void launchApp(Context ctx, Intent intent) {
        Intent target = new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean launcher = Intent.ACTION_MAIN.equals(target.getAction()) && target.hasCategory(Intent.CATEGORY_LAUNCHER);
        if (launcher) target.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            ActivityOptions options = launchOptions(ctx);
            if (launcher && target.getComponent() != null) {
                ctx.getSystemService(android.content.pm.LauncherApps.class).startMainActivity(
                        target.getComponent(), android.os.Process.myUserHandle(), null, options.toBundle());
            } else {
                ctx.startActivity(target, options.toBundle());
            }
        } catch (RuntimeException error) {
            android.util.Log.w("PcShell", "Retrying launch with Android defaults: " + target.getComponent(), error);
            try {
                ctx.startActivity(target);
            } catch (RuntimeException failure) {
                android.util.Log.e("PcShell", "Launch failed: " + target.getComponent(), failure);
                Toast.makeText(ctx, "Can't open this app or setting on this device", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
