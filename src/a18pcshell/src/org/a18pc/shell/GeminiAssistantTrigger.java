package org.a18pc.shell;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.input.InputManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.InputEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.lang.reflect.Method;

/**
 * Cursor Shake to Gemini Assistant (VeeraOS Googlebook-grade AI trigger).
 * Tracks mouse/touchpad hover motion safely via InputManager.monitorGestureInput (when
 * MONITOR_INPUT is available) or via attachHoverView() fallback on overlay bars.
 * Rapid horizontal back-and-forth shaking (>= 3 reversals in 650ms) triggers Gemini with a
 * subtle 260ms softpipe-safe radial pulse ring near the cursor.
 */
public final class GeminiAssistantTrigger {
    private static final String TAG = "VeeraGeminiShake";
    private static final long WINDOW_MS = 650L;
    private static final long COOLDOWN_MS = 1800L;
    private static final float MIN_SWING_PX = 36f;
    private static final int MIN_REVERSALS = 3;

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final WindowManager wm;

    private Object inputMonitor;
    private float lastX = Float.NaN;
    private float lastY = Float.NaN;
    private int lastDir = 0; // -1 left, +1 right
    private int reversals = 0;
    private long firstFlipMs = 0L;
    private long lastTriggerMs = 0L;
    private float lastSwingAnchorX = Float.NaN;
    private boolean suppressedByButton = false;

    public GeminiAssistantTrigger(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.wm = (WindowManager) this.ctx.getSystemService(Context.WINDOW_SERVICE);
    }

    public void start() {
        stop();
        // Best-effort global input monitor via reflection so compile works on standard SDK 36
        try {
            InputManager im = ctx.getSystemService(InputManager.class);
            if (im == null) return;
            Method m = im.getClass().getMethod("monitorGestureInput", String.class, int.class);
            inputMonitor = m.invoke(im, "veeraos-gemini-shake", 0);
            Log.i(TAG, "Global monitorGestureInput attached for Cursor Shake to Gemini");
        } catch (Throwable t) {
            // Permission or hidden API unavailable — overlay bar hover fallback remains active
            Log.d(TAG, "Global MONITOR_INPUT unavailable, using hover fallback: " + t.getMessage());
        }
    }

    public void stop() {
        if (inputMonitor != null) {
            try {
                Method dispose = inputMonitor.getClass().getMethod("dispose");
                dispose.invoke(inputMonitor);
            } catch (Throwable ignored) {}
            inputMonitor = null;
        }
    }

    /** Feed any hover/mouse MotionEvent from overlay bars or windows into the shake detector. */
    public void onMotionEvent(MotionEvent ev) {
        if (ev == null) return;
        if (!PcConfig.getBool(ctx, PcConfig.KEY_GEMINI_SHAKE, true)) return;

        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_BUTTON_PRESS) {
            suppressedByButton = true;
            resetDetector();
            return;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_BUTTON_RELEASE) {
            suppressedByButton = false;
            return;
        }
        if (suppressedByButton) return;
        if (action != MotionEvent.ACTION_HOVER_MOVE && action != MotionEvent.ACTION_MOVE) return;

        float x = ev.getRawX();
        float y = ev.getRawY();
        long now = System.currentTimeMillis();

        if (Float.isNaN(lastX)) {
            lastX = x;
            lastY = y;
            lastSwingAnchorX = x;
            return;
        }

        float dx = x - lastX;
        float dy = y - lastY;
        lastX = x;
        lastY = y;

        // Suppress vertical scrolling / flicks
        if (Math.abs(dy) > Math.abs(dx) * 1.4f && Math.abs(dy) > 10f) return;
        if (Math.abs(dx) < 6f) return;

        int dir = dx > 0 ? 1 : -1;
        if (now - firstFlipMs > WINDOW_MS) {
            reversals = 0;
            firstFlipMs = now;
            lastSwingAnchorX = x;
            lastDir = dir;
            return;
        }

        int sens = PcConfig.getInt(ctx, PcConfig.KEY_GEMINI_SHAKE_SENSITIVITY, 1);
        float minSwing = sens == 0 ? 54f : (sens == 2 ? 22f : MIN_SWING_PX);
        int minRev = sens == 0 ? 4 : (sens == 2 ? 2 : MIN_REVERSALS);

        if (lastDir != 0 && dir != lastDir) {
            if (Math.abs(x - lastSwingAnchorX) >= minSwing) {
                if (reversals == 0) firstFlipMs = now;
                reversals++;
                lastSwingAnchorX = x;
                lastDir = dir;
                if (reversals >= minRev && now - lastTriggerMs >= COOLDOWN_MS) {
                    lastTriggerMs = now;
                    resetDetector();
                    main.post(() -> triggerGemini(x, y));
                }
            }
        } else if (lastDir == 0) {
            lastDir = dir;
            lastSwingAnchorX = x;
            firstFlipMs = now;
        }
    }

    private void resetDetector() {
        lastDir = 0;
        reversals = 0;
        firstFlipMs = 0L;
        lastSwingAnchorX = Float.NaN;
    }

    /** Trigger Gemini floating assistant window with radial accent pulse ring. */
    public void triggerGemini(float rawX, float rawY) {
        Log.i(TAG, "Cursor shake detected -> launching Gemini Assistant");
        showPulseRing(rawX, rawY);

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int topInset = PcTheme.dp(ctx, 35);
        int botInset = PcTheme.dp(ctx, 62);
        int winW = Math.min(PcTheme.dp(ctx, 420), dm.widthPixels - PcTheme.dp(ctx, 32));
        int winH = Math.min(PcTheme.dp(ctx, 560), dm.heightPixels - topInset - botInset - PcTheme.dp(ctx, 24));
        int left = Math.max(PcTheme.dp(ctx, 16), Math.min(Math.round(rawX) - winW / 2, dm.widthPixels - winW - PcTheme.dp(ctx, 16)));
        int top = Math.max(topInset + PcTheme.dp(ctx, 12), Math.min(Math.round(rawY) - winH / 2, dm.heightPixels - botInset - winH - PcTheme.dp(ctx, 12)));
        Rect bounds = new Rect(left, top, left + winW, top + winH);

        int mode = PcConfig.getInt(ctx, PcConfig.KEY_GEMINI_SHAKE_MODE, 0);
        // Mode 0 = Googlebook Floating card; Mode 1 = Android Assist first
        Intent[] candidates = mode == 1
                ? new Intent[] {
                        new Intent("android.intent.action.VOICE_ASSIST"),
                        new Intent(Intent.ACTION_ASSIST),
                        ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.apps.bard"),
                        new Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/"))
                }
                : new Intent[] {
                        ctx.getPackageManager().getLaunchIntentForPackage("com.google.android.apps.bard"),
                        new Intent("android.intent.action.VOICE_ASSIST"),
                        new Intent(Intent.ACTION_ASSIST),
                        new Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/"))
                };
        for (Intent intent : candidates) {
            if (intent == null) continue;
            if (intent.resolveActivity(ctx.getPackageManager()) == null) continue;
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (mode == 0) {
                    ActivityOptions opts = ActivityOptions.makeBasic();
                    opts.setLaunchBounds(bounds);
                    ctx.startActivity(intent, opts.toBundle());
                } else {
                    ctx.startActivity(intent);
                }
                return;
            } catch (Throwable ignored) {}
        }
    }

    private void showPulseRing(float rawX, float rawY) {
        if (wm == null) return;
        try {
            int size = PcTheme.dp(ctx, 96);
            int accent = PcTheme.of(ctx).accent;
            PulseRingView ring = new PulseRingView(ctx, accent);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    size, size,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = Math.round(rawX) - size / 2;
            lp.y = Math.round(rawY) - size / 2;
            wm.addView(ring, lp);
            ring.animate().scaleX(1.35f).scaleY(1.35f).alpha(0f).setDuration(260L)
                    .withEndAction(() -> {
                        try { wm.removeView(ring); } catch (Throwable ignored) {}
                    }).start();
        } catch (Throwable ignored) {}
    }

    private static final class PulseRingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PulseRingView(Context ctx, int color) {
            super(ctx);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PcTheme.dp(ctx, 4));
            paint.setColor(color);
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - PcTheme.dp(getContext(), 6);
            c.drawCircle(cx, cy, r, paint);
        }
    }
}
