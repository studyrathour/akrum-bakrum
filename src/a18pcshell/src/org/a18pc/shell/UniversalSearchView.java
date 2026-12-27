package org.a18pc.shell;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Exact clone of Universal Search (#spot) from Golden Gate Android 18 (step_45.png):
 * - 625dp wide, 30dp radius, var(--surface), padding 10dp
 * - Input "Search apps, files, settings and the web" + "Esc" chip
 * - Suggested rows (Settings App, Files App, Chrome App, Desktop & taskbar Settings) with arrow-up-right
 */
public final class UniversalSearchView extends LinearLayout {
    private final Runnable onClose;
    private final PcTheme theme;
    private final LinearLayout hitsBox;
    private final List<Hit> allHits = new ArrayList<>();
    private final List<Hit> curHits = new ArrayList<>();

    public UniversalSearchView(Context ctx, Runnable onClose) {
        super(ctx);
        this.onClose = onClose;
        this.theme = PcTheme.of(ctx);
        loadIndex(ctx);

        setOrientation(VERTICAL);
        int pad = PcTheme.dp(ctx, 12);
        setPadding(pad, pad, pad, pad);
        setBackground(PcTheme.roundedRect(theme.surface, PcTheme.dp(ctx, 30), theme.stroke, PcTheme.dp(ctx, 1)));
        setElevation(PcConfig.isSoftpipe() ? 0 : PcTheme.dp(ctx, 18));

        // Search row
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 10));

        ImageView lens = new ImageView(ctx);
        lens.setImageDrawable(new PcIconDrawable(PcIconDrawable.SEARCH, theme.accent));
        row.addView(lens, new LayoutParams(PcTheme.dp(ctx, 22), PcTheme.dp(ctx, 22)));

        EditText input = new EditText(ctx);
        input.setHint("Search apps, files, settings and the web");
        input.setHintTextColor(theme.dim);
        input.setTextColor(theme.ink);
        input.setTextSize(17);
        input.setTypeface(PcTheme.font(ctx, 400));
        input.setSingleLine(true);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        input.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 8));
        row.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView esc = new TextView(ctx);
        esc.setText("Esc");
        esc.setTextSize(11.5f);
        esc.setTypeface(PcTheme.font(ctx, 500));
        esc.setTextColor(theme.dim);
        esc.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 5), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 5));
        esc.setBackground(PcTheme.roundedRect(PcTheme.withAlpha(theme.ink, 0x14), PcTheme.dp(ctx, 10)));
        esc.setOnClickListener(v -> onClose.run());
        row.addView(esc);
        addView(row);

        // Subtle divider
        View div = new View(ctx);
        div.setBackgroundColor(theme.stroke);
        addView(div, new LayoutParams(LayoutParams.MATCH_PARENT, PcTheme.dp(ctx, 1)));

        ScrollView sv = new ScrollView(ctx);
        hitsBox = new LinearLayout(ctx);
        hitsBox.setOrientation(VERTICAL);
        hitsBox.setPadding(PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 2));
        sv.addView(hitsBox);
        addView(sv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { render(s.toString()); }
        });
        input.setOnEditorActionListener((v, id, ev) -> {
            if (!curHits.isEmpty()) { openHit(curHits.get(0)); return true; }
            return false;
        });
        input.setOnKeyListener((v, kc, ev) -> {
            if (ev.getAction() == KeyEvent.ACTION_DOWN && kc == KeyEvent.KEYCODE_ESCAPE) {
                onClose.run();
                return true;
            }
            return false;
        });

        render("");
    }

    private void render(String query) {
        Context ctx = getContext();
        hitsBox.removeAllViews();
        curHits.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);

        TextView hdr = new TextView(ctx);
        hdr.setText(q.isEmpty() ? "Suggested" : "Results");
        hdr.setTextSize(12);
        hdr.setTypeface(PcTheme.font(ctx, 600));
        hdr.setTextColor(theme.dim);
        hdr.setPadding(PcTheme.dp(ctx, 10), 0, 0, PcTheme.dp(ctx, 6));
        hitsBox.addView(hdr);

        if (q.isEmpty()) {
            for (Hit h : allHits) {
                if (h.suggested && curHits.size() < 4) curHits.add(h);
            }
            if (curHits.size() < 4) {
                for (Hit h : allHits) {
                    if (!curHits.contains(h) && curHits.size() < 4) curHits.add(h);
                }
            }
        } else {
            for (Hit h : allHits) {
                if (h.title.toLowerCase(Locale.ROOT).contains(q) && curHits.size() < 7) {
                    curHits.add(h);
                }
            }
            final String webQ = query.trim();
            curHits.add(new Hit("Search \"" + webQ + "\" on the web", "Web",
                    new PcIconDrawable(PcIconDrawable.SEARCH, theme.accent),
                    new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(webQ))),
                    false));
        }

        for (int i = 0; i < curHits.size(); i++) {
            final Hit h = curHits.get(i);
            LinearLayout r = new LinearLayout(ctx);
            r.setOrientation(HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 10));
            if (i == 0) {
                r.setBackground(PcTheme.roundedRect(PcTheme.mix(theme.surface, theme.accent, 0.78f), PcTheme.dp(ctx, 18)));
            }
            ImageView iv = new ImageView(ctx);
            iv.setImageDrawable(h.icon);
            r.addView(iv, new LayoutParams(PcTheme.dp(ctx, 30), PcTheme.dp(ctx, 30)));

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(VERTICAL);
            TextView t = new TextView(ctx);
            t.setText(h.title);
            t.setTextSize(14);
            t.setTypeface(PcTheme.font(ctx, 500));
            t.setTextColor(theme.ink);
            TextView s = new TextView(ctx);
            s.setText(h.subtitle);
            s.setTextSize(11.5f);
            s.setTypeface(PcTheme.font(ctx, 400));
            s.setTextColor(theme.dim);
            col.addView(t);
            col.addView(s);
            LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = PcTheme.dp(ctx, 12);
            r.addView(col, clp);

            ImageView arr = new ImageView(ctx);
            arr.setImageDrawable(new PcIconDrawable(PcIconDrawable.ARROW_UP_RIGHT, theme.dim));
            r.addView(arr, new LayoutParams(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 18)));

            r.setOnClickListener(v -> openHit(h));
            hitsBox.addView(r);
        }
    }

    private void openHit(Hit h) {
        onClose.run();
        try { PcOverlayService.launchFreeform(getContext(), h.intent); }
        catch (Throwable ignored) {}
    }

    private void loadIndex(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        // Preferred Suggested items
        Intent deskSet = new Intent(ctx, DesktopSettingsActivity.class);
        deskSet.putExtra("page", "desktop");
        addPkgHit(pm, "com.android.settings", "Settings", true);
        addPkgHit(pm, "com.google.android.documentsui", "Files", true);
        addPkgHit(pm, "com.android.chrome", "Chrome", true);
        allHits.add(new Hit("Desktop & taskbar", "Settings",
                new PcIconDrawable(PcIconDrawable.MONITOR, theme.accent), deskSet, true));
        Intent wallSet = new Intent(ctx, DesktopSettingsActivity.class);
        wallSet.putExtra("page", "wallpaper");
        allHits.add(new Hit("Wallpaper & style", "Settings",
                new PcIconDrawable(PcIconDrawable.WALLPAPER, theme.accent), wallSet, false));
        allHits.add(new Hit("Wi-Fi", "Settings",
                new PcIconDrawable(PcIconDrawable.WIFI, theme.accent), new Intent(Settings.ACTION_WIFI_SETTINGS), false));
        allHits.add(new Hit("Bluetooth", "Settings",
                new PcIconDrawable(PcIconDrawable.BLUETOOTH, theme.accent), new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), false));
        allHits.add(new Hit("About PC", "Settings",
                new PcIconDrawable(PcIconDrawable.SETTINGS, theme.accent), new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), false));

        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        for (ResolveInfo ri : ris) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if ("com.android.settings".equals(pkg) || "com.google.android.documentsui".equals(pkg)
                    || "com.android.chrome".equals(pkg)) continue;
            Intent li = pm.getLaunchIntentForPackage(pkg);
            if (li != null) {
                allHits.add(new Hit(ri.loadLabel(pm).toString(), "App", ri.loadIcon(pm), li, false));
            }
        }
        Collections.sort(allHits, (a, b) -> Boolean.compare(b.suggested, a.suggested));
    }

    private void addPkgHit(PackageManager pm, String pkg, String label, boolean suggested) {
        try {
            Intent li = pm.getLaunchIntentForPackage(pkg);
            if (li != null) {
                allHits.add(new Hit(label, "App", pm.getApplicationIcon(pkg), li, suggested));
            }
        } catch (Throwable ignored) {}
    }

    private static final class Hit {
        final String title;
        final String subtitle;
        final Drawable icon;
        final Intent intent;
        final boolean suggested;
        Hit(String title, String subtitle, Drawable icon, Intent intent, boolean suggested) {
            this.title = title; this.subtitle = subtitle; this.icon = icon;
            this.intent = intent; this.suggested = suggested;
        }
    }
}
