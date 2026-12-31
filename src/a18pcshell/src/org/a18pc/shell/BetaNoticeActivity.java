package org.a18pc.shell;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * First-boot Beta Notice for VeeraOS (shown on both Live boot and first boot after install).
 * Explains that users may temporarily see Android 17 logos/branding because Google has not
 * finalized the Android 18 logo yet. Requires waiting for a 7-second countdown before OK enables.
 */
public final class BetaNoticeActivity extends Activity {
    public static final String PREF_KEY_SEEN = "veeraos_beta_notice_seen";
    public static final String EXTRA_AFTER_ACK_MODE_CHOOSER = "after_ack_mode_chooser";
    private static final int COUNTDOWN_SECONDS = 7;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int secondsLeft = COUNTDOWN_SECONDS;
    private boolean canDismiss = false;
    private boolean openModeChooserAfter = false;
    private TextView okBtn;
    private TextView timerHint;
    private ProgressBarView progressView;
    private ValueAnimator animator;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            secondsLeft--;
            if (secondsLeft <= 0) {
                secondsLeft = 0;
                canDismiss = true;
                updateOkButton();
            } else {
                updateOkButton();
                handler.postDelayed(this, 1000L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        openModeChooserAfter = getIntent() != null
                && getIntent().getBooleanExtra(EXTRA_AFTER_ACK_MODE_CHOOSER, false);
        render();
        startCountdown();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(tick);
        if (animator != null) animator.cancel();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Require the user to finish reading the 7-second beta notice before dismissing.
        if (!canDismiss) return;
        acknowledgeAndClose();
    }

    private void startCountdown() {
        secondsLeft = COUNTDOWN_SECONDS;
        canDismiss = false;
        updateOkButton();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000L);
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(COUNTDOWN_SECONDS * 1000L);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            if (progressView != null) {
                progressView.setProgress((float) a.getAnimatedValue());
            }
        });
        animator.start();
    }

    private void updateOkButton() {
        if (okBtn == null) return;
        PcTheme t = PcTheme.of(this);
        if (canDismiss) {
            okBtn.setEnabled(true);
            okBtn.setAlpha(1f);
            okBtn.setText("OK, I Understand");
            okBtn.setTextColor(t.onAccent);
            okBtn.setBackground(PcTheme.roundedRect(t.accent, PcTheme.dp(this, 26)));
            if (timerHint != null) {
                timerHint.setText("Thank you for reading the VeeraOS beta notice.");
                timerHint.setTextColor(t.accent);
            }
        } else {
            okBtn.setEnabled(false);
            okBtn.setAlpha(0.72f);
            okBtn.setText("OK (" + secondsLeft + "s)");
            okBtn.setTextColor(t.dim);
            okBtn.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 26), t.stroke, PcTheme.dp(this, 1)));
            if (timerHint != null) {
                timerHint.setText("Please read this notice — OK unlocks in " + secondsLeft
                        + " second" + (secondsLeft == 1 ? "" : "s") + ".");
                timerHint.setTextColor(t.dim);
            }
        }
    }

    private void acknowledgeAndClose() {
        if (!canDismiss) return;
        getSharedPreferences(PcConfig.PREFS, MODE_PRIVATE)
                .edit().putBoolean(PREF_KEY_SEEN, true).apply();
        try {
            Settings.Global.putInt(getContentResolver(), PREF_KEY_SEEN, 1);
        } catch (Throwable ignored) {}
        if (openModeChooserAfter) {
            Intent mi = new Intent(this, ModeChooserActivity.class);
            mi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(mi);
        }
        finish();
    }

    private void render() {
        PcTheme t = PcTheme.of(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(t.low);
        sv.setFillViewport(true);

        FrameLayout outer = new FrameLayout(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = PcTheme.dp(this, 28);
        sheet.setPadding(pad, PcTheme.dp(this, 26), pad, PcTheme.dp(this, 24));
        sheet.setBackground(PcTheme.roundedRect(t.surface, PcTheme.dp(this, 34), t.stroke, PcTheme.dp(this, 1)));

        int maxW = Math.min(getResources().getDisplayMetrics().widthPixels - PcTheme.dp(this, 36),
                PcTheme.dp(this, 680));
        outer.addView(sheet, new FrameLayout.LayoutParams(
                maxW, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        sv.addView(outer);
        setContentView(sv);

        // Top badge icon
        BadgeIconView icon = new BadgeIconView(this, t.accent, t.onAccent);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                PcTheme.dp(this, 56), PcTheme.dp(this, 56));
        ilp.bottomMargin = PcTheme.dp(this, 14);
        sheet.addView(icon, ilp);

        // Eyebrow pill
        TextView eyebrow = txt("VEERAOS · BETA NOTICE", 10.5f, t.accent, 600);
        eyebrow.setLetterSpacing(0.10f);
        eyebrow.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 5), PcTheme.dp(this, 14), PcTheme.dp(this, 5));
        eyebrow.setBackground(PcTheme.roundedRect(PcTheme.mix(t.accent, t.surface, t.dark ? 0.24f : 0.16f), PcTheme.dp(this, 16)));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.bottomMargin = PcTheme.dp(this, 12);
        sheet.addView(eyebrow, elp);

        // Title
        TextView title = txt("Important Notice Before You Start", 24f, t.ink, 600);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(-0.015f);
        sheet.addView(title);

        TextView ver = txt("VeeraOS on Android 18 Beta 2 · Build DP21.261204.009", 12.5f, t.dim, 500);
        ver.setGravity(Gravity.CENTER);
        sheet.addView(ver, lm(0, 6, 0, 18));

        // Primary explanation callout card
        LinearLayout callout = new LinearLayout(this);
        callout.setOrientation(LinearLayout.VERTICAL);
        callout.setPadding(PcTheme.dp(this, 20), PcTheme.dp(this, 16), PcTheme.dp(this, 20), PcTheme.dp(this, 16));
        callout.setBackground(PcTheme.roundedRect(
                PcTheme.mix(t.accent, t.container, t.dark ? 0.18f : 0.12f),
                PcTheme.dp(this, 24),
                PcTheme.withAlpha(t.accent, 0x66),
                PcTheme.dp(this, 1.5f)));

        callout.addView(txt("Why you may see Android 17 logos", 15f, t.ink, 600), lm(0, 0, 0, 6));
        TextView body = txt(
                "This is a Beta release of VeeraOS powered by Android 18 Beta 2. "
                        + "Because Google has not finalized the official Android 18 logo and branding yet, "
                        + "some system screens, dialogs, or easter eggs may temporarily display the Android 17 logo instead of Android 18.\n\n"
                        + "This is expected during the beta phase and will be updated automatically once Google finalizes Android 18 branding.",
                13.2f, t.ink, 400);
        body.setLineSpacing(PcTheme.dp(this, 3), 1f);
        callout.addView(body);
        sheet.addView(callout, lm(0, 0, 0, 14));

        // Two compact helpful info cards
        LinearLayout infoRow = new LinearLayout(this);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout left = infoMiniCard(t, "Installer & Updates",
                "Use OS Manager to install VeeraOS to disk with A/B slot updates and add-ons.");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        llp.rightMargin = PcTheme.dp(this, 6);
        infoRow.addView(left, llp);

        LinearLayout right = infoMiniCard(t, "Logs & Feedback",
                "Found a bug? Open OS Manager → Logs & Report to collect diagnostics and send feedback.");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = PcTheme.dp(this, 6);
        infoRow.addView(right, rlp);

        sheet.addView(infoRow, lm(0, 0, 0, 18));

        // Countdown progress bar
        progressView = new ProgressBarView(this, t.high, t.accent);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 6));
        plp.bottomMargin = PcTheme.dp(this, 14);
        sheet.addView(progressView, plp);

        // Action row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        timerHint = txt("Please read this notice — OK unlocks in 7 seconds.", 12f, t.dim, 500);
        actions.addView(timerHint, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        okBtn = new TextView(this);
        okBtn.setText("OK (7s)");
        okBtn.setTextSize(14f);
        okBtn.setTypeface(PcTheme.font(this, 600));
        okBtn.setGravity(Gravity.CENTER);
        okBtn.setMinWidth(PcTheme.dp(this, 148));
        okBtn.setPadding(PcTheme.dp(this, 24), PcTheme.dp(this, 12), PcTheme.dp(this, 24), PcTheme.dp(this, 12));
        okBtn.setOnClickListener(v -> acknowledgeAndClose());
        actions.addView(okBtn);

        sheet.addView(actions);
    }

    private LinearLayout infoMiniCard(PcTheme t, String title, String desc) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 12), PcTheme.dp(this, 14), PcTheme.dp(this, 12));
        c.setBackground(PcTheme.roundedRect(t.container, PcTheme.dp(this, 18), t.stroke, PcTheme.dp(this, 1)));
        c.addView(txt(title, 12.5f, t.accent, 600), lm(0, 0, 0, 4));
        TextView d = txt(desc, 11.5f, t.dim, 400);
        d.setLineSpacing(PcTheme.dp(this, 2), 1f);
        c.addView(d);
        return c;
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

    private static final class BadgeIconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int bg, fg;

        BadgeIconView(android.content.Context ctx, int bg, int fg) {
            super(ctx);
            this.bg = bg;
            this.fg = fg;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            paint.setColor(bg);
            c.drawCircle(cx, cy, Math.min(w, h) * 0.48f, paint);
            paint.setColor(fg);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2.5f, w * 0.065f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx, cy - h * 0.16f, cx, cy + h * 0.05f, paint);
            paint.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy + h * 0.16f, Math.max(2f, w * 0.042f), paint);
        }
    }

    private static final class ProgressBarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int track, fill;
        private float progress = 0f;

        ProgressBarView(android.content.Context ctx, int track, int fill) {
            super(ctx);
            this.track = track;
            this.fill = fill;
        }

        void setProgress(float p) {
            this.progress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float r = h / 2f;
            paint.setColor(track);
            rf.set(0, 0, w, h);
            c.drawRoundRect(rf, r, r, paint);
            if (progress > 0f) {
                paint.setColor(fill);
                rf.set(0, 0, Math.max(h, w * progress), h);
                c.drawRoundRect(rf, r, r, paint);
            }
        }
    }
}
