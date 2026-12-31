package org.a18pc.shell;

import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Exact Golden Gate Android 18 Notifications panel:
 * 346dp wide, 33dp radius, var(--bg), padding 19dp, Clear all pill.
 */
public final class NotificationsPanelView extends LinearLayout {
    private final Runnable onClose;
    private final PcTheme theme;
    private final LinearLayout listBox;
    private final TextView clearBtn;

    public NotificationsPanelView(Context ctx, Runnable onClose) {
        super(ctx);
        this.onClose = onClose;
        this.theme = PcTheme.of(ctx);

        setOrientation(VERTICAL);
        int pad = PcTheme.dp(ctx, 19);
        setPadding(pad, pad, pad, pad);
        setBackground(PcTheme.roundedRect(theme.bg, PcTheme.dp(ctx, 33), theme.stroke, PcTheme.dp(ctx, 1)));
        setElevation(PcConfig.isSoftpipe() ? 0 : PcTheme.dp(ctx, 14));

        // Header
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("Notifications");
        title.setTextSize(17);
        title.setTypeface(PcTheme.font(ctx, 600));
        title.setTextColor(theme.ink);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(head, lm(0, 0, 0, 12));

        ScrollView scroll = new ScrollView(ctx);
        listBox = new LinearLayout(ctx);
        listBox.setOrientation(VERTICAL);
        scroll.addView(listBox);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Clear all pill (right-aligned)
        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(HORIZONTAL);
        foot.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        clearBtn = new TextView(ctx);
        clearBtn.setText("Clear all");
        clearBtn.setTextSize(13);
        clearBtn.setTypeface(PcTheme.font(ctx, 500));
        clearBtn.setTextColor(theme.ink);
        clearBtn.setPadding(PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 7),
                PcTheme.dp(ctx, 14), PcTheme.dp(ctx, 7));
        clearBtn.setBackground(PcTheme.roundedRect(theme.low, PcTheme.dp(ctx, 20)));
        clearBtn.setOnClickListener(v -> {
            PcNotificationListenerService.clearAll();
            refresh();
        });
        foot.addView(clearBtn);
        addView(foot, lm(0, 12, 0, 0));

        refresh();
    }

    public void refresh() {
        Context ctx = getContext();
        listBox.removeAllViews();
        List<StatusBarNotification> items = PcNotificationListenerService.getActive();
        clearBtn.setVisibility(items.stream().anyMatch(StatusBarNotification::isClearable) ? VISIBLE : GONE);
        if (items.isEmpty()) {
            boolean connected = PcNotificationListenerService.isConnected();
            TextView status = new TextView(ctx);
            status.setText(connected ? "No notifications" : "Allow notification access");
            status.setTextColor(connected ? theme.dim : theme.accent);
            status.setGravity(Gravity.CENTER);
            status.setPadding(0, PcTheme.dp(ctx, 24), 0, PcTheme.dp(ctx, 24));
            if (!connected) status.setOnClickListener(v -> {
                onClose.run();
                SystemState.settings(ctx, android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            });
            listBox.addView(status);
            return;
        }

        PackageManager pm = ctx.getPackageManager();
        SimpleDateFormat tf = new SimpleDateFormat("h:mm a", Locale.getDefault());
        for (int idx = 0; idx < items.size(); idx++) {
            final StatusBarNotification sbn = items.get(idx);
            if (sbn.getNotification() == null) continue;
            CharSequence titleCs = sbn.getNotification().extras.getCharSequence("android.title");
            CharSequence textCs = sbn.getNotification().extras.getCharSequence("android.text");
            String title = titleCs != null ? titleCs.toString() : "";
            String body = textCs != null ? textCs.toString() : "";
            if (title.isEmpty() && body.isEmpty()) continue;

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            int cp = PcTheme.dp(ctx, 13);
            card.setPadding(cp, cp, cp, cp);
            card.setBackground(PcTheme.roundedRect(theme.low, PcTheme.dp(ctx, 19)));

            ImageView icon = new ImageView(ctx);
            try {
                Drawable d = pm.getApplicationIcon(sbn.getPackageName());
                icon.setImageDrawable(d);
            } catch (Throwable t) {
                icon.setImageDrawable(new PcIconDrawable(PcIconDrawable.BELL, theme.accent));
            }
            card.addView(icon, new LayoutParams(PcTheme.dp(ctx, 28), PcTheme.dp(ctx, 28)));

            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(VERTICAL);
            String appLabel = sbn.getPackageName();
            try {
                ApplicationInfo ai = pm.getApplicationInfo(sbn.getPackageName(), 0);
                appLabel = pm.getApplicationLabel(ai).toString();
            } catch (Throwable ignored) {}

            TextView meta = new TextView(ctx);
            meta.setText(appLabel + " · " + tf.format(new Date(sbn.getPostTime())));
            meta.setTextSize(11);
            meta.setTypeface(PcTheme.font(ctx, 400));
            meta.setTextColor(theme.dim);
            col.addView(meta);

            if (!title.isEmpty()) {
                TextView tv = new TextView(ctx);
                tv.setText(title);
                tv.setTextSize(13.5f);
                tv.setTypeface(PcTheme.font(ctx, 500));
                tv.setTextColor(theme.ink);
                tv.setMaxLines(1);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(tv);
            }
            if (!body.isEmpty()) {
                TextView bv = new TextView(ctx);
                bv.setText(body);
                bv.setTextSize(12);
                bv.setTypeface(PcTheme.font(ctx, 400));
                bv.setTextColor(theme.dim);
                bv.setMaxLines(2);
                bv.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(bv);
            }
            LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = PcTheme.dp(ctx, 10);
            card.addView(col, clp);

            card.setOnClickListener(v -> {
                onClose.run();
                PendingIntent pi = sbn.getNotification().contentIntent;
                if (pi != null) {
                    try { pi.send(); return; } catch (PendingIntent.CanceledException ignored) { }
                }
                android.content.Intent app = pm.getLaunchIntentForPackage(sbn.getPackageName());
                if (app != null) PcOverlayService.launchApp(ctx, app);
                else {
                    android.content.Intent settings = new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                    settings.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, sbn.getPackageName());
                    PcOverlayService.launchApp(ctx, settings);
                }
            });
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = PcTheme.dp(ctx, 6);
            listBox.addView(card, lp);
        }
    }

    private LayoutParams lm(int l, int t, int r, int b) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(PcTheme.dp(getContext(), l), PcTheme.dp(getContext(), t),
                PcTheme.dp(getContext(), r), PcTheme.dp(getContext(), b));
        return lp;
    }
}
