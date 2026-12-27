package org.a18pc.shell;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Native Golden Gate / Blue Iris Android 18 Desktop Home Canvas:
 * - Full-bleed Blue iris / Golden Gate wallpaper with Night Light sepia filter
 * - At-a-Glance scalloped analog clock + weekday/date + 18C weather badge
 * - Desktop shortcuts row (Drive, Keep Notes, Calendar) launching apps in freeform Desk
 */
public final class DesktopHomeActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private AnalogClockWidgetView clockView;
    private TextView weekdayTv;
    private TextView dayTv;
    private ImageView wallView;
    private LinearLayout widgetWrap;
    private LinearLayout shortcutsWrap;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateClock();
            handler.postDelayed(this, 10_000L);
        }
    };

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            render();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { getWindow().setDecorFitsSystemWindows(false); } catch (Throwable ignored) {}
        // Ensure overlay shell service is running
        try {
            startForegroundService(new Intent(this, PcOverlayService.class));
        } catch (Throwable ignored) {}
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            registerReceiver(rx, new IntentFilter(PcConfig.ACTION_CONFIG_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        } catch (Throwable ignored) {}
        render();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 10_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        try { unregisterReceiver(rx); } catch (Throwable ignored) {}
    }

    private void render() {
        PcTheme theme = PcTheme.of(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF081739);

        // Full-bleed wallpaper (#wall)
        wallView = new ImageView(this);
        wallView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bmp = PcTheme.wallpaper(this, PcConfig.getWallpaperIndex(this));
        if (bmp != null) wallView.setImageBitmap(bmp);
        if (PcConfig.isNightLight(this)) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.88f);
            ColorMatrix sepia = new ColorMatrix(new float[]{
                    1.00f, 0.22f, 0.06f, 0, 12,
                    0.08f, 0.90f, 0.04f, 0, 4,
                    0.02f, 0.08f, 0.68f, 0, -10,
                    0, 0, 0, 1, 0
            });
            cm.postConcat(sepia);
            wallView.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            wallView.clearColorFilter();
        }
        root.addView(wallView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Subtle shade tint for legibility
        View shade = new View(this);
        shade.setBackgroundColor(0x18000818);
        root.addView(shade, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // At-a-Glance Widget (#widget)
        widgetWrap = new LinearLayout(this);
        widgetWrap.setOrientation(LinearLayout.HORIZONTAL);
        widgetWrap.setGravity(Gravity.CENTER_VERTICAL);
        widgetWrap.setVisibility(PcConfig.isHideWidgets(this) ? View.GONE : View.VISIBLE);

        clockView = new AnalogClockWidgetView(this, theme);
        clockView.setOnClickListener(v -> launchPkg("com.google.android.deskclock", "com.android.deskclock", "Clock"));
        widgetWrap.addView(clockView, new LinearLayout.LayoutParams(PcTheme.dp(this, 132), PcTheme.dp(this, 132)));

        LinearLayout glance = new LinearLayout(this);
        glance.setOrientation(LinearLayout.VERTICAL);
        weekdayTv = new TextView(this);
        weekdayTv.setTextSize(31);
        weekdayTv.setSingleLine(true);
        weekdayTv.setIncludeFontPadding(false);
        weekdayTv.setTypeface(PcTheme.font(this, 500));
        weekdayTv.setTextColor(0xFFFFFFFF);
        weekdayTv.setLetterSpacing(-0.02f);
        glance.addView(weekdayTv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        dayTv = new TextView(this);
        dayTv.setTextSize(22);
        dayTv.setSingleLine(true);
        dayTv.setIncludeFontPadding(false);
        dayTv.setTypeface(PcTheme.font(this, 400));
        dayTv.setTextColor(0xEEFFFFFF);
        dayTv.setLetterSpacing(-0.01f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = PcTheme.dp(this, 4);
        glance.addView(dayTv, dLp);

        LinearLayout weather = new LinearLayout(this);
        weather.setOrientation(LinearLayout.HORIZONTAL);
        weather.setGravity(Gravity.CENTER_VERTICAL);
        weather.addView(new AnalogClockWidgetView.WeatherBadgeView(this),
                new LinearLayout.LayoutParams(PcTheme.dp(this, 35), PcTheme.dp(this, 29)));
        TextView temp = new TextView(this);
        temp.setText("18°C");
        temp.setTextSize(19);
        temp.setSingleLine(true);
        temp.setTypeface(PcTheme.font(this, 500));
        temp.setTextColor(0xFFFFFFFF);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = PcTheme.dp(this, 8);
        weather.addView(temp, tlp);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = PcTheme.dp(this, 10);
        glance.addView(weather, wlp);

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = PcTheme.dp(this, 24);
        widgetWrap.addView(glance, glp);

        FrameLayout.LayoutParams widgetLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        widgetLp.setMargins(PcTheme.dp(this, 58), PcTheme.dp(this, 78), PcTheme.dp(this, 24), 0);
        root.addView(widgetWrap, widgetLp);

        // Desktop shortcuts (#shortcuts: Drive, Keep Notes, Calendar)
        shortcutsWrap = new LinearLayout(this);
        shortcutsWrap.setOrientation(LinearLayout.HORIZONTAL);
        shortcutsWrap.setVisibility(PcConfig.isHideShortcuts(this) ? View.GONE : View.VISIBLE);
        addShortcut("Drive", "com.google.android.apps.docs", PcIconDrawable.FOLDER, 0xFF34A853);
        addShortcut("Keep Notes", "com.google.android.keep", PcIconDrawable.NOTES, 0xFFFBBC04);
        addShortcut("Calendar", "com.google.android.calendar", PcIconDrawable.CALENDAR, 0xFF4285F4);

        FrameLayout.LayoutParams scLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        scLp.setMargins(PcTheme.dp(this, 44), PcTheme.dp(this, 248), 0, 0);
        root.addView(shortcutsWrap, scLp);

        updateClock();
        setContentView(root);
    }

    private void addShortcut(String label, String pkg, int fallbackIcon, int fallbackColor) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(PcTheme.dp(this, 4), PcTheme.dp(this, 8), PcTheme.dp(this, 4), PcTheme.dp(this, 8));

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(PcTheme.roundedRect(0xFFFFFFFF, PcTheme.dp(this, 24)));
        ImageView iv = new ImageView(this);
        Drawable d = null;
        try {
            d = getPackageManager().getApplicationIcon(pkg);
        } catch (Throwable ignored) {}
        if (d != null) {
            iv.setImageDrawable(d);
            iconWrap.addView(iv, new FrameLayout.LayoutParams(
                    PcTheme.dp(this, 46), PcTheme.dp(this, 46), Gravity.CENTER));
        } else {
            iv.setImageDrawable(new PcIconDrawable(fallbackIcon, fallbackColor));
            iconWrap.addView(iv, new FrameLayout.LayoutParams(
                    PcTheme.dp(this, 26), PcTheme.dp(this, 26), Gravity.CENTER));
        }
        cell.addView(iconWrap, new LinearLayout.LayoutParams(PcTheme.dp(this, 48), PcTheme.dp(this, 48)));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(PcTheme.font(this, 500));
        tv.setTextColor(0xFFFFFFFF);
        tv.setShadowLayer(4f, 0f, 1f, 0x88000000);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                PcTheme.dp(this, 82), LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = PcTheme.dp(this, 7);
        cell.addView(tv, tlp);

        cell.setOnClickListener(v -> launchPkg(pkg, "", label));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                PcTheme.dp(this, 84), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = PcTheme.dp(this, 10);
        shortcutsWrap.addView(cell, lp);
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
        Toast.makeText(this, label + " shortcut ready", Toast.LENGTH_SHORT).show();
    }
}
