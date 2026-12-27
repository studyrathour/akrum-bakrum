package org.a18pc.shell;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Translucent shortcut activity for toggling Start Menu, Control Center, or Notifications
 * from external launchers or keybindings.
 */
public final class StartMenuTriggerActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(this, DesktopSettingsActivity.class));
            finish();
            return;
        }
        String action = getIntent() != null ? getIntent().getAction() : null;
        if (action == null) action = PcOverlayService.ACTION_TOGGLE_START;
        Intent svc = new Intent(this, PcOverlayService.class);
        svc.setAction(action);
        try {
            startForegroundService(svc);
        } catch (Throwable ignored) {
            try { startService(svc); } catch (Throwable ignored2) {}
        }
        finish();
    }
}
