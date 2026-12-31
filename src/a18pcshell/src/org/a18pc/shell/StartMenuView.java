package org.a18pc.shell;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Exact clone of all 3 Golden Gate Android 18 App Launchers:
 *   0. Start menu       (616dp, 32dp radius, Category / Grid / List switcher, 3x2 category cards)
 *   1. Classic Launchpad (full-screen wallpaper scrim, centered search + X, 7x5 grid, corner gear)
 *   2. Modern library   (500dp, sticky horizontal filter chips, 5-col Suggested + categories)
 */
public final class StartMenuView extends LinearLayout {
    public interface Host {
        void closePopups();
        void openControlCenter();
        void requestPowerAction(String action);
    }

    private static final String[] CATS = {
            "Productivity", "Communication", "Entertainment",
            "Creativity", "Explore", "Utilities"
    };

    private final Host host;
    private final PcTheme theme;
    private final int style;
    private final List<AppEntry> allApps = new ArrayList<>();
    private final Map<String, List<AppEntry>> categorized = new LinkedHashMap<>();
    private final List<AppEntry> visibleApps = new ArrayList<>();

    private EditText searchBox;
    private LinearLayout contentArea;
    private int startViewMode;
    private String openFolder = null;
    private String modernFilter = "All";

    public StartMenuView(Context ctx, AppCatalog catalog, Host host) {
        super(ctx);
        this.host = host;
        this.theme = PcTheme.of(ctx);
        this.style = PcConfig.getLauncherStyle(ctx);
        this.startViewMode = PcConfig.getStartView(ctx);

        setOrientation(VERTICAL);
        loadApps(catalog);

        if (style == PcConfig.LAUNCHER_CLASSIC) {
            buildClassicLaunchpad(ctx);
        } else if (style == PcConfig.LAUNCHER_MODERN) {
            buildModernLibrary(ctx);
        } else {
            buildStartMenu(ctx);
        }
    }

    private void buildStartMenu(Context ctx) {
        int pad = PcTheme.dp(ctx, 20);
        setPadding(0, 0, 0, 0);
        setBackground(PcTheme.roundedRect(theme.surface, PcTheme.dp(ctx, 32), theme.stroke, PcTheme.dp(ctx, 1)));
        setElevation(PcConfig.isSoftpipe() ? 0 : PcTheme.dp(ctx, 16));
        if (!PcConfig.isSoftpipe()) {
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        // Top search box
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(VERTICAL);
        top.setPadding(pad, pad, pad, PcTheme.dp(ctx, 8));
        top.addView(buildSearchBox(ctx, theme.container, theme.ink, theme.dim, "Search apps"));

        // "All apps" + Category / Grid / List switcher
        LinearLayout sub = new LinearLayout(ctx);
        sub.setOrientation(HORIZONTAL);
        sub.setGravity(Gravity.CENTER_VERTICAL);
        TextView hdr = new TextView(ctx);
        hdr.setText("All apps");
        hdr.setTextSize(17);
        hdr.setTypeface(PcTheme.font(ctx, 600));
        hdr.setTextColor(theme.ink);
        sub.addView(hdr, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout switcher = new LinearLayout(ctx);
        switcher.setOrientation(HORIZONTAL);
        switcher.setPadding(PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3));
        switcher.setBackground(PcTheme.roundedRect(theme.container, PcTheme.dp(ctx, 32)));
        String[] labels = {"Category", "Grid", "List"};
        int[] icons = {PcIconDrawable.VIEW_CATEGORY, PcIconDrawable.VIEW_GRID, PcIconDrawable.VIEW_LIST};
        TextView[] tabRefs = new TextView[3];
        ImageView[] icRefs = new ImageView[3];
        LinearLayout[] boxRefs = new LinearLayout[3];
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            LinearLayout tab = new LinearLayout(ctx);
            tab.setOrientation(HORIZONTAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 12), PcTheme.dp(ctx, 6));
            ImageView iv = new ImageView(ctx);
            tab.addView(iv, new LayoutParams(PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 14)));
            TextView tv = new TextView(ctx);
            tv.setText(labels[i]);
            tv.setTextSize(12.5f);
            tv.setTypeface(PcTheme.font(ctx, 500));
            LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.leftMargin = PcTheme.dp(ctx, 5);
            tab.addView(tv, tlp);
            tabRefs[i] = tv;
            icRefs[i] = iv;
            boxRefs[i] = tab;
            tab.setOnClickListener(v -> {
                startViewMode = mode;
                openFolder = null;
                PcConfig.setStartView(ctx, mode);
                styleTabs(boxRefs, icRefs, tabRefs, icons, mode);
                post(() -> renderStartContent(searchBox != null ? searchBox.getText().toString() : ""));
            });
            switcher.addView(tab);
        }
        styleTabs(boxRefs, icRefs, tabRefs, icons, startViewMode);
        sub.addView(switcher);
        top.addView(sub, lm(0, 14, 0, 4));
        addView(top);

        ScrollView scroll = new ScrollView(ctx);
        contentArea = new LinearLayout(ctx);
        contentArea.setOrientation(VERTICAL);
        contentArea.setPadding(pad, PcTheme.dp(ctx, 6), pad, PcTheme.dp(ctx, 12));
        scroll.addView(contentArea);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        addView(buildFooter(ctx));
        renderStartContent("");
    }

    private void buildModernLibrary(Context ctx) {
        int pad = PcTheme.dp(ctx, 16);
        setBackground(PcTheme.roundedRect(theme.surface, PcTheme.dp(ctx, 32), theme.stroke, PcTheme.dp(ctx, 1)));
        setElevation(PcConfig.isSoftpipe() ? 0 : PcTheme.dp(ctx, 16));

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(VERTICAL);
        top.setPadding(pad, pad, pad, PcTheme.dp(ctx, 8));
        top.addView(buildSearchBox(ctx, theme.container, theme.ink, theme.dim, "Search apps"));

        // Sticky horizontal filter chips
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(ctx);
        chips.setOrientation(HORIZONTAL);
        List<String> chipList = new ArrayList<>();
        chipList.add("All");
        Collections.addAll(chipList, CATS);
        TextView[] chipTvs = new TextView[chipList.size()];
        for (int i = 0; i < chipList.size(); i++) {
            final String cat = chipList.get(i);
            TextView tv = new TextView(ctx);
            tv.setText(cat);
            tv.setTextSize(12.5f);
            tv.setTypeface(PcTheme.font(ctx, 500));
            tv.setPadding(PcTheme.dp(ctx, 13), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 13), PcTheme.dp(ctx, 6));
            chipTvs[i] = tv;
            tv.setOnClickListener(v -> {
                modernFilter = cat;
                for (int j = 0; j < chipTvs.length; j++) {
                    boolean sel = chipList.get(j).equals(modernFilter);
                    chipTvs[j].setTextColor(sel ? theme.onAccent : theme.ink);
                    chipTvs[j].setBackground(PcTheme.roundedRect(sel ? theme.accent : theme.container, PcTheme.dp(ctx, 20)));
                }
                renderModernContent(searchBox.getText().toString());
            });
            LayoutParams clp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            clp.rightMargin = PcTheme.dp(ctx, 6);
            chips.addView(tv, clp);
        }
        for (int j = 0; j < chipTvs.length; j++) {
            boolean sel = j == 0;
            chipTvs[j].setTextColor(sel ? theme.onAccent : theme.ink);
            chipTvs[j].setBackground(PcTheme.roundedRect(sel ? theme.accent : theme.container, PcTheme.dp(ctx, 20)));
        }
        hsv.addView(chips);
        top.addView(hsv, lm(0, 12, 0, 2));
        addView(top);

        ScrollView scroll = new ScrollView(ctx);
        contentArea = new LinearLayout(ctx);
        contentArea.setOrientation(VERTICAL);
        contentArea.setPadding(pad, PcTheme.dp(ctx, 4), pad, PcTheme.dp(ctx, 12));
        scroll.addView(contentArea);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        addView(buildFooter(ctx));
        renderModernContent("");
    }

    private void buildClassicLaunchpad(Context ctx) {
        // Fullscreen dark wallpaper scrim
        FrameLayout bgWrap = new FrameLayout(ctx);
        Bitmap wall = PcTheme.wallpaper(ctx, PcConfig.getWallpaperIndex(ctx));
        if (wall != null) {
            ImageView wi = new ImageView(ctx);
            wi.setImageBitmap(wall);
            wi.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bgWrap.addView(wi, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        View scrim = new View(ctx);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC030E29, 0xBF07132C}));
        bgWrap.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout inner = new LinearLayout(ctx);
        inner.setOrientation(VERTICAL);
        inner.setPadding(PcTheme.dp(ctx, 48), PcTheme.dp(ctx, 24), PcTheme.dp(ctx, 48), PcTheme.dp(ctx, 84));

        // Centered search + close button
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        View sb = buildSearchBox(ctx, 0xFF172D51, 0xFFE3EBFF, 0xFFB9CEEF, "Search apps");
        bar.addView(sb, new LayoutParams(PcTheme.dp(ctx, 520), PcTheme.dp(ctx, 46)));
        FrameLayout close = new FrameLayout(ctx);
        close.setBackground(PcTheme.roundedRect(0x22E3EBFF, PcTheme.dp(ctx, 22)));
        ImageView x = new ImageView(ctx);
        x.setImageDrawable(new PcIconDrawable(PcIconDrawable.CLOSE, 0xFFE3EBFF));
        close.addView(x, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 18), Gravity.CENTER));
        close.setOnClickListener(v -> host.closePopups());
        LayoutParams clp = new LayoutParams(PcTheme.dp(ctx, 40), PcTheme.dp(ctx, 40));
        clp.leftMargin = PcTheme.dp(ctx, 14);
        bar.addView(close, clp);
        inner.addView(bar, lm(0, 0, 0, 22));

        ScrollView scroll = new ScrollView(ctx);
        contentArea = new LinearLayout(ctx);
        contentArea.setOrientation(VERTICAL);
        scroll.addView(contentArea);
        inner.addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        bgWrap.addView(inner, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Bottom-right gear button ("Desktop & taskbar")
        FrameLayout gear = new FrameLayout(ctx);
        gear.setBackground(PcTheme.roundedRect(0x28FFFFFF, PcTheme.dp(ctx, 20)));
        ImageView giv = new ImageView(ctx);
        giv.setImageDrawable(new PcIconDrawable(PcIconDrawable.SETTINGS, 0xFFFFFFFF));
        gear.addView(giv, new FrameLayout.LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20), Gravity.CENTER));
        gear.setOnClickListener(v -> {
            host.closePopups();
            Intent i = new Intent(ctx, DesktopSettingsActivity.class);
            i.putExtra("page", "desktop");
            PcOverlayService.launchFreeform(ctx, i);
        });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                PcTheme.dp(ctx, 40), PcTheme.dp(ctx, 40), Gravity.BOTTOM | Gravity.END);
        glp.setMargins(0, 0, PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 88));
        bgWrap.addView(gear, glp);

        addView(bgWrap, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        renderClassicContent("");
    }

    private LinearLayout buildSearchBox(Context ctx, int bg, int ink, int dim, String hint) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        wrap.setPadding(PcTheme.dp(ctx, 16), 0, PcTheme.dp(ctx, 12), 0);
        wrap.setBackground(PcTheme.roundedRect(bg, PcTheme.dp(ctx, 32)));

        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(PcIconDrawable.SEARCH, dim));
        wrap.addView(iv, new LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20)));

        searchBox = new EditText(ctx);
        searchBox.setHint(hint);
        searchBox.setHintTextColor(dim);
        searchBox.setTextColor(ink);
        searchBox.setTextSize(14.5f);
        searchBox.setTypeface(PcTheme.font(ctx, 400));
        searchBox.setSingleLine(true);
        searchBox.setBackgroundColor(Color.TRANSPARENT);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_GO);
        searchBox.setPadding(PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 10), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 10));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString();
                if (style == PcConfig.LAUNCHER_CLASSIC) renderClassicContent(q);
                else if (style == PcConfig.LAUNCHER_MODERN) renderModernContent(q);
                else renderStartContent(q);
            }
        });
        searchBox.setOnEditorActionListener((v, id, ev) -> {
            if (!visibleApps.isEmpty()) {
                launchApp(visibleApps.get(0));
                return true;
            }
            return false;
        });
        searchBox.setOnKeyListener((v, kc, ev) -> {
            if (ev.getAction() == KeyEvent.ACTION_DOWN && kc == KeyEvent.KEYCODE_ESCAPE) {
                if (searchBox.getText().length() > 0) searchBox.setText("");
                else if (openFolder != null) { openFolder = null; renderStartContent(""); }
                else host.closePopups();
                return true;
            }
            return false;
        });
        searchBox.requestFocus();
        wrap.addView(searchBox, new LayoutParams(0, PcTheme.dp(ctx, 46), 1f));
        return wrap;
    }

    private LinearLayout buildFooter(Context ctx) {
        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(PcTheme.dp(ctx, 22), 0, PcTheme.dp(ctx, 18), 0);
        foot.setBackground(PcTheme.asymmetricRect(theme.container,
                0, 0, PcTheme.dp(ctx, 32), PcTheme.dp(ctx, 32)));
        foot.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, PcTheme.dp(ctx, 58)));

        // Left: Desktop & taskbar
        LinearLayout setup = new LinearLayout(ctx);
        setup.setOrientation(HORIZONTAL);
        setup.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mon = new ImageView(ctx);
        mon.setImageDrawable(new PcIconDrawable(PcIconDrawable.MONITOR, theme.ink));
        setup.addView(mon, new LayoutParams(PcTheme.dp(ctx, 18), PcTheme.dp(ctx, 18)));
        TextView lbl = new TextView(ctx);
        lbl.setText("Desktop & taskbar");
        lbl.setTextSize(13.5f);
        lbl.setTypeface(PcTheme.font(ctx, 500));
        lbl.setTextColor(theme.ink);
        LayoutParams llp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        llp.leftMargin = PcTheme.dp(ctx, 10);
        setup.addView(lbl, llp);
        setup.setOnClickListener(v -> {
            host.closePopups();
            Intent i = new Intent(ctx, DesktopSettingsActivity.class);
            i.putExtra("page", "desktop");
            PcOverlayService.launchFreeform(ctx, i);
        });
        foot.addView(setup);
        foot.addView(new View(ctx), new LayoutParams(0, 1, 1f));

        // Right: Settings gear + Power
        foot.addView(footIcon(ctx, PcIconDrawable.SETTINGS, () -> {
            host.closePopups();
            PcOverlayService.launchFreeform(ctx, new Intent(ctx, DesktopSettingsActivity.class));
        }));
        View sp = new View(ctx);
        foot.addView(sp, new LayoutParams(PcTheme.dp(ctx, 8), 1));
        foot.addView(footIcon(ctx, PcIconDrawable.POWER, () -> {
            PopupMenu pm = new PopupMenu(ctx, foot);
            pm.getMenu().add(0, 1, 0, "Lock desktop");
            pm.getMenu().add(0, 3, 2, "Power menu");
            pm.setOnMenuItemClickListener(it -> {
                host.closePopups();
                if (it.getItemId() == 1) host.requestPowerAction("lock");
                else host.requestPowerAction("power");
                return true;
            });
            pm.show();
        }));
        return foot;
    }

    private View footIcon(Context ctx, int icon, Runnable onClick) {
        FrameLayout f = new FrameLayout(ctx);
        int s = PcTheme.dp(ctx, 36);
        f.setLayoutParams(new LayoutParams(s, s));
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(new PcIconDrawable(icon, theme.ink));
        int is = PcTheme.dp(ctx, 19);
        f.addView(iv, new FrameLayout.LayoutParams(is, is, Gravity.CENTER));
        f.setOnClickListener(v -> onClick.run());
        return f;
    }

    private void styleTabs(LinearLayout[] boxes, ImageView[] ics, TextView[] tvs, int[] icons, int sel) {
        for (int i = 0; i < 3; i++) {
            boolean on = (i == sel);
            boxes[i].setBackground(on ? PcTheme.roundedRect(theme.accent, PcTheme.dp(getContext(), 28)) : null);
            int c = on ? theme.onAccent : theme.ink;
            tvs[i].setTextColor(c);
            ics[i].setImageDrawable(new PcIconDrawable(icons[i], c));
        }
    }

    private void renderStartContent(String query) {
        Context ctx = getContext();
        contentArea.removeAllViews();
        visibleApps.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            List<AppEntry> matches = filterApps(q);
            visibleApps.addAll(matches);
            addAppGrid(ctx, matches, 6, theme.ink, 46);
            return;
        }
        if (openFolder != null) {
            LinearLayout fh = new LinearLayout(ctx);
            fh.setOrientation(HORIZONTAL);
            fh.setGravity(Gravity.CENTER_VERTICAL);
            ImageView back = new ImageView(ctx);
            back.setImageDrawable(new PcIconDrawable(PcIconDrawable.ARROW_BACK, theme.ink));
            fh.addView(back, new LayoutParams(PcTheme.dp(ctx, 20), PcTheme.dp(ctx, 20)));
            TextView ft = new TextView(ctx);
            ft.setText(openFolder);
            ft.setTextSize(16);
            ft.setTypeface(PcTheme.font(ctx, 600));
            ft.setTextColor(theme.ink);
            LayoutParams flp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            flp.leftMargin = PcTheme.dp(ctx, 8);
            fh.addView(ft, flp);
            fh.setOnClickListener(v -> { openFolder = null; renderStartContent(""); });
            contentArea.addView(fh, lm(0, 0, 0, 12));
            List<AppEntry> list = categorized.get(openFolder);
            if (list != null) {
                visibleApps.addAll(list);
                addAppGrid(ctx, list, 6, theme.ink, 46);
            }
            return;
        }
        if (startViewMode == PcConfig.VIEW_GRID) {
            visibleApps.addAll(allApps);
            addAppGrid(ctx, allApps, 6, theme.ink, 46);
        } else if (startViewMode == PcConfig.VIEW_LIST) {
            visibleApps.addAll(allApps);
            String lastLetter = "";
            for (AppEntry ae : allApps) {
                String ch = ae.label.isEmpty() ? "#" : ae.label.substring(0, 1).toUpperCase(Locale.ROOT);
                if (!ch.equals(lastLetter)) {
                    lastLetter = ch;
                    TextView sec = new TextView(ctx);
                    sec.setText(ch);
                    sec.setTextSize(15);
                    sec.setTypeface(PcTheme.font(ctx, 600));
                    sec.setTextColor(theme.accent);
                    contentArea.addView(sec, lm(4, 10, 0, 4));
                }
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 7), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 7));
                ImageView iv = new ImageView(ctx);
                iv.setImageDrawable(ae.icon);
                row.addView(iv, new LayoutParams(PcTheme.dp(ctx, 34), PcTheme.dp(ctx, 34)));
                TextView tv = new TextView(ctx);
                tv.setText(ae.label);
                tv.setTextSize(14);
                tv.setTypeface(PcTheme.font(ctx, 400));
                tv.setTextColor(theme.ink);
                LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                tlp.leftMargin = PcTheme.dp(ctx, 12);
                row.addView(tv, tlp);
                row.setOnClickListener(v -> launchApp(ae));
                row.setOnLongClickListener(v -> { showAppMenu(v, ae); return true; });
                row.setOnGenericMotionListener((v, ev) -> {
                    if (ev.getActionMasked() == android.view.MotionEvent.ACTION_BUTTON_PRESS
                            && ev.getActionButton() == android.view.MotionEvent.BUTTON_SECONDARY) {
                        showAppMenu(v, ae);
                        return true;
                    }
                    return false;
                });
                contentArea.addView(row);
            }
        } else {
            // 3x2 Category Cards matching step_2.png!
            visibleApps.addAll(allApps);
            GridLayout g = new GridLayout(ctx);
            g.setColumnCount(3);
            int gapX = PcTheme.dp(ctx, 14);
            int gapY = PcTheme.dp(ctx, 12);
            for (int i = 0; i < CATS.length; i++) {
                final String cat = CATS[i];
                List<AppEntry> items = categorized.get(cat);
                if (items == null) items = Collections.emptyList();
                LinearLayout tile = new LinearLayout(ctx);
                tile.setOrientation(VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);

                // 2x2 rounded card of top 3 apps + mini 4-app folder
                LinearLayout card = new LinearLayout(ctx);
                card.setOnClickListener(v -> { openFolder = cat; renderStartContent(""); });
                card.setOrientation(VERTICAL);
                card.setGravity(Gravity.CENTER);
                int cp = PcTheme.dp(ctx, 12);
                card.setPadding(cp, cp, cp, cp);
                card.setBackground(PcTheme.roundedRect(theme.soft, PcTheme.dp(ctx, 24)));

                for (int r = 0; r < 2; r++) {
                    LinearLayout rBox = new LinearLayout(ctx);
                    rBox.setOrientation(HORIZONTAL);
                    rBox.setGravity(Gravity.CENTER);
                    for (int col = 0; col < 2; col++) {
                        int idx = r * 2 + col;
                        if (idx < 3 && idx < items.size()) {
                            final AppEntry ae = items.get(idx);
                            ImageView iv = new ImageView(ctx);
                            iv.setImageDrawable(ae.icon);
                            LayoutParams ilp = new LayoutParams(PcTheme.dp(ctx, 42), PcTheme.dp(ctx, 42));
                            ilp.setMargins(PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 5), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 5));
                            iv.setTooltipText(ae.label);
                            iv.setContentDescription(ae.label);
                            iv.setOnClickListener(v -> launchApp(ae));
                            iv.setOnLongClickListener(v -> { showAppMenu(v, ae); return true; });
                            iv.setOnGenericMotionListener((v, ev) -> {
                                if (ev.getActionMasked() == android.view.MotionEvent.ACTION_BUTTON_PRESS
                                        && ev.getActionButton() == android.view.MotionEvent.BUTTON_SECONDARY) {
                                    showAppMenu(v, ae);
                                    return true;
                                }
                                return false;
                            });
                            rBox.addView(iv, ilp);
                        } else {
                            // Mini 2x2 folder icon button
                            LinearLayout mini = new LinearLayout(ctx);
                            mini.setOrientation(VERTICAL);
                            mini.setGravity(Gravity.CENTER);
                            mini.setPadding(PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3), PcTheme.dp(ctx, 3));
                            for (int mr = 0; mr < 2; mr++) {
                                LinearLayout mrow = new LinearLayout(ctx);
                                mrow.setOrientation(HORIZONTAL);
                                for (int mc = 0; mc < 2; mc++) {
                                    int midx = 3 + mr * 2 + mc;
                                    ImageView miv = new ImageView(ctx);
                                    if (midx < items.size()) miv.setImageDrawable(items.get(midx).icon);
                                    LayoutParams mlp = new LayoutParams(PcTheme.dp(ctx, 16), PcTheme.dp(ctx, 16));
                                    mlp.setMargins(PcTheme.dp(ctx, 1.5f), PcTheme.dp(ctx, 1.5f),
                                            PcTheme.dp(ctx, 1.5f), PcTheme.dp(ctx, 1.5f));
                                    mrow.addView(miv, mlp);
                                }
                                mini.addView(mrow);
                            }
                            LayoutParams mlp = new LayoutParams(PcTheme.dp(ctx, 42), PcTheme.dp(ctx, 42));
                            mlp.setMargins(PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 5), PcTheme.dp(ctx, 6), PcTheme.dp(ctx, 5));
                            mini.setOnClickListener(v -> { openFolder = cat; renderStartContent(""); });
                            rBox.addView(mini, mlp);
                        }
                    }
                    card.addView(rBox);
                }
                tile.addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

                LinearLayout cap = new LinearLayout(ctx);
                cap.setOrientation(HORIZONTAL);
                cap.setGravity(Gravity.CENTER);
                TextView cname = new TextView(ctx);
                cname.setText(cat);
                cname.setTextSize(12.5f);
                cname.setTypeface(PcTheme.font(ctx, 500));
                cname.setTextColor(theme.ink);
                cap.addView(cname);
                ImageView ch = new ImageView(ctx);
                ch.setImageDrawable(new PcIconDrawable(PcIconDrawable.CHEVRON_RIGHT, theme.dim));
                LayoutParams chlp = new LayoutParams(PcTheme.dp(ctx, 13), PcTheme.dp(ctx, 13));
                chlp.leftMargin = PcTheme.dp(ctx, 2);
                cap.addView(ch, chlp);
                cap.setOnClickListener(v -> { openFolder = cat; renderStartContent(""); });
                tile.addView(cap, lm(0, 6, 0, 0));

                GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                glp.width = 0;
                glp.height = GridLayout.LayoutParams.WRAP_CONTENT;
                glp.columnSpec = GridLayout.spec(i % 3, 1f);
                glp.rowSpec = GridLayout.spec(i / 3);
                glp.setMargins(i % 3 == 0 ? 0 : gapX / 2, 0, i % 3 == 2 ? 0 : gapX / 2, gapY);
                g.addView(tile, glp);
            }
            contentArea.addView(g);
        }
    }

    private void renderModernContent(String query) {
        Context ctx = getContext();
        contentArea.removeAllViews();
        visibleApps.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            List<AppEntry> matches = filterApps(q);
            visibleApps.addAll(matches);
            addAppGrid(ctx, matches, 5, theme.ink, 44);
            return;
        }
        if ("All".equals(modernFilter)) {
            TextView sh = sectionHeader(ctx, "Suggested");
            contentArea.addView(sh, lm(4, 4, 0, 8));
            List<AppEntry> sug = allApps.subList(0, Math.min(5, allApps.size()));
            visibleApps.addAll(sug);
            addAppGrid(ctx, sug, 5, theme.ink, 44);
            for (String cat : CATS) {
                List<AppEntry> list = categorized.get(cat);
                if (list == null || list.isEmpty()) continue;
                contentArea.addView(sectionHeader(ctx, cat), lm(4, 14, 0, 8));
                addAppGrid(ctx, list, 5, theme.ink, 44);
            }
        } else {
            List<AppEntry> list = categorized.get(modernFilter);
            if (list != null) {
                visibleApps.addAll(list);
                contentArea.addView(sectionHeader(ctx, modernFilter), lm(4, 4, 0, 8));
                addAppGrid(ctx, list, 5, theme.ink, 44);
            }
        }
    }

    private void renderClassicContent(String query) {
        Context ctx = getContext();
        contentArea.removeAllViews();
        visibleApps.clear();
        List<AppEntry> list = query.trim().isEmpty() ? allApps : filterApps(query.trim().toLowerCase(Locale.ROOT));
        visibleApps.addAll(list);
        addAppGrid(ctx, list, 7, 0xFFFFFFFF, 50);
    }

    private void addAppGrid(Context ctx, List<AppEntry> apps, int cols, int labelColor, int iconDp) {
        int rows = (apps.size() + cols - 1) / cols;
        int cellRadius = PcTheme.dp(ctx, 16);
        int highlight = PcTheme.withAlpha(theme.ink, theme.dark ? 0x22 : 0x16);
        int pressed = PcTheme.withAlpha(theme.accent, 0x33);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            row.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= apps.size()) {
                    View spacer = new View(ctx);
                    row.addView(spacer, new LayoutParams(0, 1, 1f));
                    continue;
                }
                final AppEntry ae = apps.get(idx);
                LinearLayout cell = new LinearLayout(ctx);
                cell.setOrientation(VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 8), PcTheme.dp(ctx, 4), PcTheme.dp(ctx, 8));

                android.graphics.drawable.StateListDrawable sld = new android.graphics.drawable.StateListDrawable();
                sld.addState(new int[]{android.R.attr.state_pressed}, PcTheme.roundedRect(pressed, cellRadius));
                sld.addState(new int[]{android.R.attr.state_hovered}, PcTheme.roundedRect(highlight, cellRadius));
                sld.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
                cell.setBackground(sld);
                cell.setClickable(true);
                cell.setFocusable(true);

                ImageView iv = new ImageView(ctx);
                iv.setImageDrawable(ae.icon);
                cell.addView(iv, new LayoutParams(PcTheme.dp(ctx, iconDp), PcTheme.dp(ctx, iconDp)));

                TextView tv = new TextView(ctx);
                tv.setText(ae.label);
                tv.setTextSize(12);
                tv.setTypeface(PcTheme.font(ctx, 500));
                tv.setTextColor(labelColor);
                tv.setGravity(Gravity.CENTER);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                tlp.topMargin = PcTheme.dp(ctx, 6);
                cell.addView(tv, tlp);

                cell.setOnClickListener(v -> launchApp(ae));
                cell.setOnLongClickListener(v -> { showAppMenu(v, ae); return true; });
                cell.setOnGenericMotionListener((v, ev) -> {
                    if (ev.getActionMasked() == android.view.MotionEvent.ACTION_BUTTON_PRESS
                            && ev.getActionButton() == android.view.MotionEvent.BUTTON_SECONDARY) {
                        showAppMenu(v, ae);
                        return true;
                    }
                    return false;
                });
                row.addView(cell, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            }
            contentArea.addView(row);
        }
    }

    private TextView sectionHeader(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTypeface(PcTheme.font(ctx, 600));
        tv.setTextColor(theme.ink);
        return tv;
    }

    private List<AppEntry> filterApps(String q) {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry ae : allApps) {
            if (ae.label.toLowerCase(Locale.ROOT).contains(q)
                    || ae.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(ae);
            }
        }
        return out;
    }

    private void showAppMenu(View anchor, AppEntry ae) {
        Context ctx = getContext();
        PopupMenu pm = new PopupMenu(ctx, anchor);
        pm.getMenu().add(0, 1, 0, "Open");
        boolean pinned = PcConfig.getPinnedApps(ctx).contains(ae.pkg);
        pm.getMenu().add(0, 2, 1, pinned ? "Unpin from taskbar" : "Pin to taskbar");
        pm.getMenu().add(0, 4, 2, "Add shortcut to desktop");
        pm.getMenu().add(0, 3, 3, "App info");
        pm.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) launchApp(ae);
            else if (it.getItemId() == 2) PcConfig.togglePinnedApp(ctx, ae.pkg);
            else if (it.getItemId() == 4) {
                boolean added = PcConfig.addDesktopShortcut(ctx, ae.pkg);
                android.widget.Toast.makeText(ctx, added ? "Added to desktop" : "Already on desktop",
                        android.widget.Toast.LENGTH_SHORT).show();
            } else {
                host.closePopups();
                Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + ae.pkg));
                PcOverlayService.launchFreeform(ctx, i);
            }
            return true;
        });
        pm.show();
    }

    private void launchApp(AppEntry ae) {
        host.closePopups();
        PcOverlayService.launchApp(getContext(), ae.intent);
    }

    void updateApps(AppCatalog catalog) {
        loadApps(catalog);
        String q = searchBox.getText().toString();
        if (style == PcConfig.LAUNCHER_CLASSIC) renderClassicContent(q);
        else if (style == PcConfig.LAUNCHER_MODERN) renderModernContent(q);
        else renderStartContent(q);
    }

    private void loadApps(AppCatalog catalog) {
        allApps.clear();
        for (String c : CATS) categorized.put(c, new ArrayList<>());
        for (AppCatalog.App app : catalog.apps) {
            String label = app.pkg.equals(getContext().getPackageName()) ? "Desktop & taskbar" : app.label;
            AppEntry entry = new AppEntry(app.pkg, label, app.newIcon(getContext()), app.intent);
            allApps.add(entry);
            categorized.get(guessCategory(app.pkg, label)).add(entry);
        }
    }

    private static String guessCategory(String pkg, String label) {
        String s = (pkg + " " + label).toLowerCase(Locale.ROOT);
        if (s.contains("docs") || s.contains("sheet") || s.contains("slide") || s.contains("drive")
                || s.contains("calendar") || s.contains("keep") || s.contains("note") || s.contains("task"))
            return "Productivity";
        if (s.contains("mail") || s.contains("gm") || s.contains("messag") || s.contains("contact")
                || s.contains("meet") || s.contains("chat") || s.contains("phone") || s.contains("dialer"))
            return "Communication";
        if (s.contains("youtube") || s.contains("music") || s.contains("video") || s.contains("tv")
                || s.contains("play") && (s.contains("book") || s.contains("game")) || s.contains("news"))
            return "Entertainment";
        if (s.contains("photo") || s.contains("camera") || s.contains("record") || s.contains("snapseed")
                || s.contains("art") || s.contains("lens"))
            return "Creativity";
        if (s.contains("chrome") || s.contains("map") || s.contains("gemini") || s.contains("earth")
                || s.contains("search") || s.contains("googlequicksearch") || s.contains("translate")
                || s.contains("weather") || s.contains("browser"))
            return "Explore";
        return "Utilities";
    }

    private LayoutParams lm(int l, int t, int r, int b) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(PcTheme.dp(getContext(), l), PcTheme.dp(getContext(), t),
                PcTheme.dp(getContext(), r), PcTheme.dp(getContext(), b));
        return lp;
    }

    private static final class AppEntry {
        final String pkg;
        final String label;
        final Drawable icon;
        final Intent intent;
        AppEntry(String pkg, String label, Drawable icon, Intent intent) {
            this.intent = intent;
            this.pkg = pkg; this.label = label; this.icon = icon;
        }
    }
}
