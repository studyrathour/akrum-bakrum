package org.a18pc.shell;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/**
 * Starts the A18 PC Desktop Shell automatically on boot when overlay permission is available.
 */
public final class PcBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!PcConfig.getBool(ctx, PcConfig.KEY_OVERLAY_BARS_ENABLED, true)) return;
        if (Settings.canDrawOverlays(ctx)) {
            Intent svc = new Intent(ctx, PcOverlayService.class);
            try {
                ctx.startForegroundService(svc);
            } catch (Throwable ignored) {}
        }
    }
}
