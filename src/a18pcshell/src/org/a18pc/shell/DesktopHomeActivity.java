package org.a18pc.shell;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Native transparent Home surface riding over Android's real WallpaperService
 * (zero refresh/flicker when apps open or close). Supports drag-to-move clock
 * widget, drag-to-move and removable desktop shortcuts, and right-click menus.
 */
public final class DesktopHomeActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private AnalogClockWidgetView clockView;
    private TextView weekdayTv;
    private TextView dayTv;
    private FrameLayout desktop;
    private LinearLayout widgetWrap;
    private final List<View> shortcutViews = new ArrayList<>();
    private int appearance;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateClock();
            handler.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L);
        }
    };

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (desktop == null) return;
            if (appearance != appearanceKey()) {
                appearance = appearanceKey();
                applyAppearanceAndLayout();
            } else {
                rebuildShortcuts();
                applyWidgetPos();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!PcConfig.isSoftpipe()) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        }
        try { getWindow().setDecorFitsSystemWindows(false); } catch (Throwable ignored) {}
        getWindow().setBackgroundDrawable(makeFallbackBackdrop());
        try {
            startForegroundService(new Intent(this, PcOverlayService.class));
        } catch (Throwable ignored) {}
        buildDesktop();
    }

    private android.graphics.drawable.GradientDrawable makeFallbackBackdrop() {
        boolean rose = PcConfig.getPalette(this) == PcConfig.PALETTE_GOLDEN_GATE;
        boolean light = PcConfig.isLightTheme(this);
        int[] colors;
        if (rose) {
            colors = light
                    ? new int[]{0xFFFFE5F1, 0xFFFFC9E1, 0xFFE9A8CC}
                    : new int[]{0xFF28172B, 0xFF41243E, 0xFF1D0F24};
        } else {
            colors = light
                    ? new int[]{0xFFE8F1FF, 0xFFCFE0FF, 0xFF9EC2FF}
                    : new int[]{0xFF071A38, 0xFF0F2D5C, 0xFF061328};
        }
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, colors);
        return gd;
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            registerReceiver(rx, new IntentFilter(PcConfig.ACTION_CONFIG_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        } catch (Throwable ignored) {}
        // Never tear down or rebuild the desktop/bars on resume — only update clock text!
        updateClock();
        if (appearance != appearanceKey()) {
            appearance = appearanceKey();
            applyAppearanceAndLayout();
        }
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 60_000L - System.currentTimeMillis() % 60_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        try { unregisterReceiver(rx); } catch (Throwable ignored) {}
    }

    private int appearanceKey() {
        return java.util.Objects.hash(
                PcConfig.getPalette(this),
                PcConfig.isHideWidgets(this),
                PcConfig.isHideShortcuts(this),
                PcConfig.isLightTheme(this));
    }

    private void buildDesktop() {
        appearance = appearanceKey();
        PcTheme theme = PcTheme.of(this);
        FrameLayout root = new FrameLayout(this);
        // Instant lightweight palette gradient fallback prevents solid black flash on boot/ANR recovery
        root.setBackground(makeFallbackBackdrop());

        // Subtle legibility scrim
        View shade = new View(this);
        shade.setBackgroundColor(0x14000818);
        root.addView(shade, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Right-click / long-press on empty desktop opens desktop menu
        root.setOnLongClickListener(v -> {
            showDesktopMenu(v);
            return true;
        });
        root.setOnGenericMotionListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS
                    && ev.getActionButton() == MotionEvent.BUTTON_SECONDARY) {
                showDesktopMenu(v);
                return true;
            }
            return false;
        });

        // Movable At-a-Glance scalloped Clock + Date widget
        widgetWrap = new LinearLayout(this);
        widgetWrap.setOrientation(LinearLayout.HORIZONTAL);
        widgetWrap.setGravity(Gravity.CENTER_VERTICAL);
        widgetWrap.setVisibility(PcConfig.isHideWidgets(this) ? View.GONE : View.VISIBLE);

        clockView = new AnalogClockWidgetView(this, theme);
        widgetWrap.addView(clockView, new LinearLayout.LayoutParams(PcTheme.dp(this, 132), PcTheme.dp(this, 132)));

        LinearLayout glance = new LinearLayout(this);
        glance.setOrientation(LinearLayout.VERTICAL);
        weekdayTv = new TextView(this);
        weekdayTv.setTextSize(31);
        weekdayTv.setSingleLine(true);
        weekdayTv.setIncludeFontPadding(false);
        weekdayTv.setTypeface(PcTheme.font(this, 500));
        weekdayTv.setTextColor(0xFFFFFFFF);
        weekdayTv.setShadowLayer(6f, 0f, 1f, 0x66000000);
        weekdayTv.setLetterSpacing(-0.02f);
        glance.addView(weekdayTv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        dayTv = new TextView(this);
        dayTv.setTextSize(22);
        dayTv.setSingleLine(true);
        dayTv.setIncludeFontPadding(false);
        dayTv.setTypeface(PcTheme.font(this, 400));
        dayTv.setTextColor(0xEEFFFFFF);
        dayTv.setShadowLayer(5f, 0f, 1f, 0x66000000);
        dayTv.setLetterSpacing(-0.01f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = PcTheme.dp(this, 4);
        glance.addView(dayTv, dLp);

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = PcTheme.dp(this, 24);
        widgetWrap.addView(glance, glp);

        FrameLayout.LayoutParams widgetLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        root.addView(widgetWrap, widgetLp);

        attachDragAndMenu(widgetWrap,
                () -> launchPkg("com.google.android.deskclock", "com.android.deskclock", "Clock"),
                this::showWidgetMenu,
                (xDp, yDp) -> PcConfig.setWidgetPos(this, xDp, yDp));

        desktop = root;
        applyWidgetPos();
        rebuildShortcuts();
        updateClock();
        setContentView(root);
    }

    private void applyAppearanceAndLayout() {
        if (desktop == null) return;
        PcTheme theme = PcTheme.of(this);
        if (widgetWrap != null) {
            widgetWrap.removeViewAt(0);
            clockView = new AnalogClockWidgetView(this, theme);
            widgetWrap.addView(clockView, 0, new LinearLayout.LayoutParams(PcTheme.dp(this, 132), PcTheme.dp(this, 132)));
            widgetWrap.setVisibility(PcConfig.isHideWidgets(this) ? View.GONE : View.VISIBLE);
        }
        applyWidgetPos();
        rebuildShortcuts();
        updateClock();
    }

    private void applyWidgetPos() {
        if (widgetWrap == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) widgetWrap.getLayoutParams();
        lp.leftMargin = PcTheme.dp(this, PcConfig.getWidgetX(this));
        lp.topMargin = PcTheme.dp(this, PcConfig.getWidgetY(this));
        widgetWrap.setLayoutParams(lp);
    }

    private void rebuildShortcuts() {
        if (desktop == null) return;
        for (View v : shortcutViews) desktop.removeView(v);
        shortcutViews.clear();
        if (PcConfig.isHideShortcuts(this)) return;

        PackageManager pm = getPackageManager();
        for (PcConfig.DesktopShortcut sc : PcConfig.getDesktopShortcuts(this)) {
            Intent launch = pm.getLaunchIntentForPackage(sc.pkg);
            if (launch == null) continue;
            ResolveInfo app = pm.resolveActivity(launch, 0);
            if (app == null || !app.activityInfo.exported) continue;
            View v = buildShortcutView(sc, app.loadLabel(pm).toString(), app.loadIcon(pm), launch);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    PcTheme.dp(this, 86), FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.START);
            lp.leftMargin = PcTheme.dp(this, sc.xDp);
            lp.topMargin = PcTheme.dp(this, sc.yDp);
            desktop.addView(v, lp);
            shortcutViews.add(v);
        }
    }

    private View buildShortcutView(PcConfig.DesktopShortcut sc, String label, Drawable d, Intent launch) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(PcTheme.dp(this, 4), PcTheme.dp(this, 6), PcTheme.dp(this, 4), PcTheme.dp(this, 6));

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(PcTheme.roundedRect(0xFFFFFFFF, PcTheme.dp(this, 24)));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(d);
        iconWrap.addView(iv, new FrameLayout.LayoutParams(PcTheme.dp(this, 46), PcTheme.dp(this, 46), Gravity.CENTER));
        cell.addView(iconWrap, new LinearLayout.LayoutParams(PcTheme.dp(this, 48), PcTheme.dp(this, 48)));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setSingleLine(true);
        tv.setTypeface(PcTheme.font(this, 500));
        tv.setTextColor(0xFFFFFFFF);
        tv.setShadowLayer(4f, 0f, 1f, 0x99000000);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                PcTheme.dp(this, 82), LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = PcTheme.dp(this, 6);
        cell.addView(tv, tlp);

        attachDragAndMenu(cell,
                () -> PcOverlayService.launchApp(this, launch),
                anchor -> showShortcutMenu(anchor, sc, launch),
                (xDp, yDp) -> PcConfig.updateDesktopShortcutPos(this, sc.pkg, xDp, yDp));
        return cell;
    }

    private interface PosSaver { void save(float xDp, float yDp); }
    private interface AnchorAction { void run(View anchor); }

    private void attachDragAndMenu(View target, Runnable onClick, AnchorAction onMenu, PosSaver onDrop) {
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        final float density = getResources().getDisplayMetrics().density;
        target.setOnGenericMotionListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS
                    && ev.getActionButton() == MotionEvent.BUTTON_SECONDARY) {
                onMenu.run(v);
                return true;
            }
            return false;
        });
        target.setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY;
            int startLeft, startTop;
            boolean dragging;
            boolean longFired;
            final Runnable lpRun = () -> {
                if (!dragging) {
                    longFired = true;
                    onMenu.run(target);
                }
            };

            @Override public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getButtonState() == MotionEvent.BUTTON_SECONDARY) return false;
                int a = ev.getActionMasked();
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
                if (a == MotionEvent.ACTION_DOWN) {
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    startLeft = lp.leftMargin;
                    startTop = lp.topMargin;
                    dragging = false;
                    longFired = false;
                    handler.postDelayed(lpRun, ViewConfiguration.getLongPressTimeout());
                    return true;
                } else if (a == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getRawX() - downRawX;
                    float dy = ev.getRawY() - downRawY;
                    if (!dragging && !longFired && Math.hypot(dx, dy) > slop * 1.4f) {
                        dragging = true;
                        handler.removeCallbacks(lpRun);
                    }
                    if (dragging && desktop != null) {
                        int maxX = Math.max(0, desktop.getWidth() - v.getWidth());
                        int maxY = Math.max(0, desktop.getHeight() - v.getHeight() - PcTheme.dp(DesktopHomeActivity.this, 72));
                        lp.leftMargin = Math.max(0, Math.min(maxX, Math.round(startLeft + dx)));
                        lp.topMargin = Math.max(PcTheme.dp(DesktopHomeActivity.this, 36), Math.min(maxY, Math.round(startTop + dy)));
                        v.setLayoutParams(lp);
                    }
                    return true;
                } else if (a == MotionEvent.ACTION_UP) {
                    handler.removeCallbacks(lpRun);
                    if (dragging) {
                        onDrop.save(lp.leftMargin / density, lp.topMargin / density);
                    } else if (!longFired) {
                        onClick.run();
                    }
                    return true;
                } else if (a == MotionEvent.ACTION_CANCEL) {
                    handler.removeCallbacks(lpRun);
                    return true;
                }
                return false;
            }
        });
    }

    private void showShortcutMenu(View anchor, PcConfig.DesktopShortcut sc, Intent launch) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Open");
        boolean pinned = PcConfig.getPinnedApps(this).contains(sc.pkg);
        pm.getMenu().add(0, 2, 1, pinned ? "Unpin from taskbar" : "Pin to taskbar");
        pm.getMenu().add(0, 3, 2, "Remove from desktop");
        pm.getMenu().add(0, 4, 3, "App info");
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: PcOverlayService.launchApp(this, launch); break;
                case 2: PcConfig.togglePinnedApp(this, sc.pkg); break;
                case 3: PcConfig.removeDesktopShortcut(this, sc.pkg); break;
                case 4: PcOverlayService.launchApp(this, TaskTracker.appInfoIntent(sc.pkg)); break;
            }
            return true;
        });
        pm.show();
    }

    private void showWidgetMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Open Clock");
        pm.getMenu().add(0, 2, 1, "Open Calendar");
        pm.getMenu().add(0, 3, 2, "Reset widget position");
        pm.getMenu().add(0, 4, 3, "Hide clock widget");
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: launchPkg("com.google.android.deskclock", "com.android.deskclock", "Clock"); break;
                case 2: launchPkg("com.google.android.calendar", "com.android.calendar", "Calendar"); break;
                case 3: PcConfig.resetWidgetPos(this); applyWidgetPos(); break;
                case 4:
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_WIDGETS, true);
                    PcConfig.notifyChanged(this);
                    break;
            }
            return true;
        });
        pm.show();
    }

    private void showDesktopMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Add app shortcut…");
        pm.getMenu().add(0, 2, 1, PcConfig.isHideWidgets(this) ? "Show clock widget" : "Hide clock widget");
        pm.getMenu().add(0, 3, 2, PcConfig.isHideShortcuts(this) ? "Show shortcuts" : "Hide shortcuts");
        pm.getMenu().add(0, 4, 3, "Wallpaper & style");
        pm.getMenu().add(0, 5, 4, "Desktop & taskbar");
        pm.getMenu().add(0, 6, 5, "Android Settings");
        pm.setOnMenuItemClickListener(it -> {
            switch (it.getItemId()) {
                case 1: showAddShortcutDialog(); break;
                case 2:
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_WIDGETS, !PcConfig.isHideWidgets(this));
                    PcConfig.notifyChanged(this);
                    break;
                case 3:
                    PcConfig.putBool(this, PcConfig.KEY_HIDE_SHORTCUTS, !PcConfig.isHideShortcuts(this));
                    PcConfig.notifyChanged(this);
                    break;
                case 4: {
                    Intent wi = new Intent(this, DesktopSettingsActivity.class);
                    wi.putExtra("page", "wallpaper");
                    PcOverlayService.launchFreeform(this, wi);
                    break;
                }
                case 5: {
                    Intent di = new Intent(this, DesktopSettingsActivity.class);
                    di.putExtra("page", "desktop");
                    PcOverlayService.launchFreeform(this, di);
                    break;
                }
                case 6: PcOverlayService.launchApp(this, new Intent(Settings.ACTION_SETTINGS)); break;
            }
            return true;
        });
        pm.show();
    }

    private void showAddShortcutDialog() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(q, 0);
        ris.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        List<String> labels = new ArrayList<>();
        List<String> pkgs = new ArrayList<>();
        for (ResolveInfo ri : ris) {
            if (ri.activityInfo == null || !ri.activityInfo.exported) continue;
            pkgs.add(ri.activityInfo.packageName);
            labels.add(ri.loadLabel(pm).toString());
        }
        new AlertDialog.Builder(this)
                .setTitle("Add app shortcut")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    boolean added = PcConfig.addDesktopShortcut(this, pkgs.get(which));
                    Toast.makeText(this, added ? "Shortcut added" : "Already on desktop", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateClock() {
        Date now = new Date();
        if (weekdayTv != null) weekdayTv.setText(new SimpleDateFormat("EEEE", Locale.getDefault()).format(now));
        if (dayTv != null) dayTv.setText(new SimpleDateFormat("MMMM d", Locale.getDefault()).format(now));
        if (clockView != null) clockView.invalidate();
    }

    private void launchPkg(String p1, String p2, String label) {
        try {
            PackageManager pm = getPackageManager();
            Intent i = pm.getLaunchIntentForPackage(p1);
            if (i == null && !p2.isEmpty()) i = pm.getLaunchIntentForPackage(p2);
            if (i != null) {
                PcOverlayService.launchFreeform(this, i);
                return;
            }
        } catch (Throwable ignored) {}
        Toast.makeText(this, label + " is unavailable", Toast.LENGTH_SHORT).show();
    }
}
