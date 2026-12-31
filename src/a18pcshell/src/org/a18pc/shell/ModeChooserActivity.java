package org.a18pc.shell;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Boot-time and switch-any-time OS Mode chooser:
 * - Stock Mode: native Google Pixel OS status bar, taskbar, launcher, and full Google Settings
 * - Customized Mode: CapivaOS Control Center + Golden Gate desktop, taskbar/dock, and Start menu
 * Default navigation on both: 3-button (0), switchable to Gesture (2).
 */
public final class ModeChooserActivity extends Activity {
    public static final String ACTION_MODE_APPLIED = "org.a18pc.shell.ACTION_MODE_APPLIED";

    private boolean selectedStock;
    private int selectedNav; // 0 = 3-button (default), 2 = gesture
    private boolean switching = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView statusTv;

    private final BroadcastReceiver appliedReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!ACTION_MODE_APPLIED.equals(intent.getAction())) return;
            switching = false;
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        selectedStock = PcConfig.isStockMode(this);
        selectedNav = PcConfig.getNavMode(this);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(ACTION_MODE_APPLIED);
        registerReceiver(appliedReceiver, f, Context.RECEIVER_EXPORTED);
    }

    @Override
    protected void onPause() {
        try { unregisterReceiver(appliedReceiver); } catch (Throwable ignored) {}
        super.onPause();
    }

    private void render() {
        PcTheme theme = PcTheme.of(this);
        final int bg = theme.low;
        final int sheetBg = theme.surface;
        final int cardBg = theme.container;
        final int cardActive = PcTheme.mix(theme.accent, theme.surface, theme.dark ? 0.22f : 0.16f);
        final int ink = theme.ink;
        final int dim = theme.dim;
        final int teal = 0xFF1C6872;
        final int accent = theme.accent;
        final int onAccent = theme.onAccent;
        final int primaryContainer = PcTheme.mix(accent, sheetBg, theme.dark ? 0.24f : 0.18f);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);

        FrameLayout outer = new FrameLayout(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = PcTheme.dp(this, 28);
        sheet.setPadding(pad, PcTheme.dp(this, 24), pad, PcTheme.dp(this, 24));
        sheet.setBackground(PcTheme.roundedRect(sheetBg, PcTheme.dp(this, 34), theme.stroke, PcTheme.dp(this, 1)));

        int maxW = Math.min(getResources().getDisplayMetrics().widthPixels - PcTheme.dp(this, 32),
                PcTheme.dp(this, 860));
        outer.addView(sheet, new FrameLayout.LayoutParams(
                maxW, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        sv.addView(outer);
        setContentView(sv);

        // M3 Expressive eyebrow pill (WRAP_CONTENT, centered)
        TextView eyebrow = txt("ANDROID 18 · MATERIAL 3 EXPRESSIVE", 10.5f, accent, 600);
        eyebrow.setLetterSpacing(0.08f);
        eyebrow.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 5), PcTheme.dp(this, 14), PcTheme.dp(this, 5));
        eyebrow.setBackground(PcTheme.roundedRect(primaryContainer, PcTheme.dp(this, 16)));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = PcTheme.dp(this, 12);
        sheet.addView(eyebrow, elp);

        // Title + subtitle
        TextView title = txt("Choose OS Mode", 28, ink, 600);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(-0.02f);
        sheet.addView(title);

        TextView sub = txt("Switch between Stock Google Pixel OS and Customized Desktop any time", 13.5f, dim, 400);
        sub.setGravity(Gravity.CENTER);
        sheet.addView(sub, lm(0, 6, 0, 20));

        // Side-by-side M3 Expressive mode cards
        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout stockCard = buildModeCard(
                true,
                "Stock Mode",
                "Google Pixel OS",
                "Native Pixel status bar, always-on Pixel taskbar, launcher & Google Settings.",
                "Always-on taskbar",
                selectedStock,
                cardBg, cardActive, accent, ink, dim,
                () -> {
                    if (switching) return;
                    selectedStock = true;
                    selectedNav = 0; // Keeps Android 18 Pixel taskbar persistently visible
                    render();
                });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        slp.rightMargin = PcTheme.dp(this, 10);
        cards.addView(stockCard, slp);

        LinearLayout customCard = buildModeCard(
                false,
                "Customized Mode",
                "VeeraOS Desktop",
                "VeeraOS Control Center, Start Menu & Dock / Single Bar / Standard.",
                "Default: Gesture nav",
                !selectedStock,
                cardBg, cardActive, teal, ink, dim,
                () -> {
                    if (switching) return;
                    selectedStock = false;
                    selectedNav = 2;
                    render();
                });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = PcTheme.dp(this, 10);
        cards.addView(customCard, clp);
        sheet.addView(cards, lm(0, 0, 0, 18));

        // Connected M3 Expressive navigation mode selector
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setGravity(Gravity.CENTER_VERTICAL);
        navRow.setPadding(PcTheme.dp(this, 18), PcTheme.dp(this, 12), PcTheme.dp(this, 12), PcTheme.dp(this, 12));
        navRow.setBackground(PcTheme.roundedRect(cardBg, PcTheme.dp(this, 26), theme.stroke, PcTheme.dp(this, 1)));

        LinearLayout navLabelCol = new LinearLayout(this);
        navLabelCol.setOrientation(LinearLayout.VERTICAL);
        navLabelCol.addView(txt("Navigation mode", 14f, ink, 600));
        navLabelCol.addView(txt("Applies to both Stock and Customized mode", 11.5f, dim, 400));
        navRow.addView(navLabelCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout segTrack = new LinearLayout(this);
        segTrack.setOrientation(LinearLayout.HORIZONTAL);
        int sp = PcTheme.dp(this, 4);
        segTrack.setPadding(sp, sp, sp, sp);
        segTrack.setBackground(PcTheme.roundedRect(theme.high, PcTheme.dp(this, 24)));
        segTrack.addView(pillToggle("Gesture", selectedNav == 2, accent, onAccent, dim, () -> {
            if (switching) return;
            selectedNav = 2;
            render();
        }));
        View navGap = new View(this);
        segTrack.addView(navGap, new LinearLayout.LayoutParams(PcTheme.dp(this, 4), 1));
        segTrack.addView(pillToggle("3-button", selectedNav == 0, accent, onAccent, dim, () -> {
            if (switching) return;
            selectedNav = 0;
            render();
        }));
        navRow.addView(segTrack);
        sheet.addView(navRow, lm(0, 0, 0, 20));

        // M3 Expressive action row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        statusTv = txt(switching ? "Switching OS mode…" : "You can switch again from Settings or the OS Mode app.",
                12f, dim, 400);
        actions.addView(statusTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cancelBtn = new TextView(this);
        cancelBtn.setText("Keep current");
        cancelBtn.setTextSize(13.5f);
        cancelBtn.setTypeface(PcTheme.font(this, 500));
        cancelBtn.setTextColor(ink);
        cancelBtn.setPadding(PcTheme.dp(this, 20), PcTheme.dp(this, 12), PcTheme.dp(this, 20), PcTheme.dp(this, 12));
        cancelBtn.setBackground(PcTheme.roundedRect(theme.high, PcTheme.dp(this, 26)));
        cancelBtn.setOnClickListener(v -> finish());
        actions.addView(cancelBtn);

        View agap = new View(this);
        actions.addView(agap, new LinearLayout.LayoutParams(PcTheme.dp(this, 10), 1));

        TextView applyBtn = new TextView(this);
        String targetLabel = selectedStock ? "Enter Stock Mode" : "Enter Customized Mode";
        applyBtn.setText(switching ? "Applying…" : targetLabel);
        applyBtn.setTextSize(13.5f);
        applyBtn.setTypeface(PcTheme.font(this, 600));
        applyBtn.setTextColor(selectedStock ? onAccent : 0xFFFFFFFF);
        applyBtn.setPadding(PcTheme.dp(this, 26), PcTheme.dp(this, 12), PcTheme.dp(this, 26), PcTheme.dp(this, 12));
        applyBtn.setBackground(PcTheme.roundedRect(selectedStock ? accent : teal, PcTheme.dp(this, 26)));
        applyBtn.setOnClickListener(v -> applyChoice());
        actions.addView(applyBtn);

        sheet.addView(actions);
    }

    private void applyChoice() {
        if (switching) return;
        switching = true;
        render();
        boolean ok = PcConfig.requestOsMode(this, selectedStock, selectedNav);
        if (!ok) {
            switching = false;
            Toast.makeText(this, "Could not write mode switch request", Toast.LENGTH_SHORT).show();
            render();
            return;
        }
        // Fallback close after 8s if daemon doesn't broadcast back
        handler.postDelayed(() -> {
            if (!isFinishing()) {
                switching = false;
                finish();
            }
        }, 8000L);
    }

    private LinearLayout buildModeCard(boolean stock, String title, String subtitle, String desc,
                                       String badge, boolean active, int bg, int activeBg,
                                       int accent, int ink, int dim, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = PcTheme.dp(this, 16);
        card.setPadding(p, p, p, p);
        float radius = PcTheme.dp(this, active ? 30 : 22);
        card.setBackground(PcTheme.roundedRect(active ? activeBg : bg, radius,
                active ? accent : 0x22FFFFFF, PcTheme.dp(this, active ? 2.5f : 1)));

        ModePreviewView pv = new ModePreviewView(this, stock, selectedNav == 2);
        card.addView(pv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 116)));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = txt(title, 17f, ink, 600);
        head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        int badgeText = stock && active ? PcTheme.of(this).onAccent : (active ? 0xFFFFFFFF : dim);
        TextView b = txt(active ? "✓ Selected" : badge, 10.5f, badgeText, 600);
        b.setPadding(PcTheme.dp(this, 10), PcTheme.dp(this, 5), PcTheme.dp(this, 10), PcTheme.dp(this, 5));
        b.setBackground(PcTheme.roundedRect(active ? accent : 0x1FFFFFFF, PcTheme.dp(this, 14)));
        head.addView(b);
        card.addView(head, lm(0, 12, 0, 2));

        int subColor = (!stock && PcTheme.of(this).dark) ? PcTheme.mix(accent, 0xFFFFFFFF, 0.55f) : accent;
        card.addView(txt(subtitle, 12f, subColor, 600), lm(0, 0, 0, 6));
        card.addView(txt(desc, 12f, dim, 400));

        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    private TextView pillToggle(String label, boolean active, int accent, int onAccent, int dim, Runnable onClick) {
        TextView tv = txt(label, 12.5f, active ? onAccent : dim, active ? 600 : 500);
        tv.setPadding(PcTheme.dp(this, 18), PcTheme.dp(this, 9), PcTheme.dp(this, 18), PcTheme.dp(this, 9));
        tv.setBackground(PcTheme.roundedRect(active ? accent : Color.TRANSPARENT, PcTheme.dp(this, 20)));
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private TextView txt(String s, float sp, int color, int weight) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setIncludeFontPadding(false);
        tv.setTypeface(PcTheme.font(this, weight));
        tv.setTextColor(color);
        return tv;
    }

    private LinearLayout.LayoutParams lm(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(PcTheme.dp(this, l), PcTheme.dp(this, t), PcTheme.dp(this, r), PcTheme.dp(this, b));
        return lp;
    }

    /** Crisp miniature OS wireframe preview for Stock Pixel OS vs Customized CapivaOS/Golden Gate. */
    private static final class ModePreviewView extends View {
        private final boolean stock;
        private final boolean gesture;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();

        ModePreviewView(Context ctx, boolean stock, boolean gesture) {
            super(ctx);
            this.stock = stock;
            this.gesture = gesture;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float r = PcTheme.dp(getContext(), 14);
            // Screen background
            paint.setColor(stock ? 0xFF1A2847 : 0xFF0A2444);
            rf.set(0, 0, w, h);
            c.drawRoundRect(rf, r, r, paint);

            if (stock) {
                // Pixel status bar
                paint.setColor(0x55FFFFFF);
                c.drawRoundRect(new RectF(14, 10, 56, 16), 3, 3, paint);
                c.drawRoundRect(new RectF(w - 58, 10, w - 14, 16), 3, 3, paint);
                // Pixel home search pill + 4 icons
                paint.setColor(0xCCFFFFFF);
                c.drawRoundRect(new RectF(w * 0.24f, h * 0.36f, w * 0.76f, h * 0.48f), 12, 12, paint);
                for (int i = 0; i < 4; i++) {
                    paint.setColor(i == 0 ? 0xFF4C8DFF : (i == 1 ? 0xFF34A853 : (i == 2 ? 0xFFEA4335 : 0xFFFBBC05)));
                    float cx = w * (0.28f + i * 0.146f);
                    c.drawCircle(cx, h * 0.64f, 8, paint);
                }
                // Stock bottom nav bar
                paint.setColor(0xCC111827);
                c.drawRect(0, h - 22, w, h, paint);
                paint.setColor(0xFFFFFFFF);
                if (gesture) {
                    c.drawRoundRect(new RectF(w * 0.38f, h - 12, w * 0.62f, h - 8), 2, 2, paint);
                } else {
                    c.drawCircle(w * 0.36f, h - 11, 3.2f, paint);
                    c.drawCircle(w * 0.50f, h - 11, 3.8f, paint);
                    c.drawRect(w * 0.63f - 3.2f, h - 14.2f, w * 0.63f + 3.2f, h - 7.8f, paint);
                }
            } else {
                // Top bar
                paint.setColor(0x55FFFFFF);
                c.drawRoundRect(new RectF(12, 8, 52, 13), 2.5f, 2.5f, paint);
                // CapivaOS floating Control Center preview
                paint.setColor(0xFFB1CBD0);
                c.drawRoundRect(new RectF(w - 86, 20, w - 12, h - 28), 10, 10, paint);
                paint.setColor(0xFF1C6872);
                c.drawRoundRect(new RectF(w - 78, 28, w - 34, 36), 4, 4, paint);
                paint.setColor(0xFFD6E4E7);
                c.drawRoundRect(new RectF(w - 78, 41, w - 50, 52), 5, 5, paint);
                c.drawRoundRect(new RectF(w - 46, 41, w - 18, 52), 5, 5, paint);
                c.drawRoundRect(new RectF(w - 78, 56, w - 50, 67), 5, 5, paint);
                c.drawRoundRect(new RectF(w - 46, 56, w - 18, 67), 5, 5, paint);
                // Clock widget left
                paint.setColor(0xCCD8E8FF);
                c.drawCircle(36, 46, 15, paint);
                // Custom taskbar
                paint.setColor(0xEE141E2B);
                c.drawRect(0, h - 22, w, h, paint);
                for (int i = 0; i < 6; i++) {
                    paint.setColor(i == 0 ? 0xFF4C8DFF : 0xFFD9E6FF);
                    c.drawCircle(w * (0.28f + i * 0.088f), h - 11, 5.2f, paint);
                }
            }
        }
    }
}
