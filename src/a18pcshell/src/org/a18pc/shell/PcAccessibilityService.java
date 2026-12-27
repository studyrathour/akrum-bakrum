package org.a18pc.shell;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Handles PC desktop navigation buttons (Back/Home/Recents/Lock/Screenshot/Power)
 * and global keyboard shortcuts (Meta/Win -> Start, Win+A -> Control Center, Win+N -> Notifications).
 */
public final class PcAccessibilityService extends AccessibilityService {
    private static PcAccessibilityService sInstance;
    private static volatile String sActiveAppLabel = "Desktop";
    private boolean metaDownAlone = false;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        sInstance = this;
        dispatchOverlayAction(PcOverlayService.ACTION_REBUILD);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (sInstance == this) sInstance = null;
    }

    public static PcAccessibilityService instance() {
        return sInstance;
    }

    public static String activeAppLabel() {
        return sActiveAppLabel != null ? sActiveAppLabel : "Desktop";
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && event.getPackageName() != null) {
            String pkg = event.getPackageName().toString();
            if ("org.a18pc.shell".equals(pkg) || "com.android.systemui".equals(pkg)
                    || "android".equals(pkg)) {
                return;
            }
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                CharSequence lbl = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                if (lbl != null && lbl.length() > 0) {
                    String next = lbl.toString();
                    if (!next.equals(sActiveAppLabel)) {
                        sActiveAppLabel = next;
                        PcOverlayService.notifyActiveAppChanged();
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onInterrupt() {}

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int action = event.getAction();
        boolean isMetaKey = (code == KeyEvent.KEYCODE_META_LEFT || code == KeyEvent.KEYCODE_META_RIGHT);

        if (isMetaKey) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                metaDownAlone = true;
            } else if (action == KeyEvent.ACTION_UP && metaDownAlone) {
                metaDownAlone = false;
                dispatchOverlayAction(PcOverlayService.ACTION_TOGGLE_START);
                return true;
            }
            return false;
        }

        if (action == KeyEvent.ACTION_DOWN && event.isMetaPressed()) {
            metaDownAlone = false;
            if (code == KeyEvent.KEYCODE_A) {
                dispatchOverlayAction(PcOverlayService.ACTION_TOGGLE_CONTROL_CENTER);
                return true;
            }
            if (code == KeyEvent.KEYCODE_N) {
                dispatchOverlayAction(PcOverlayService.ACTION_TOGGLE_NOTIFICATIONS);
                return true;
            }
        }
        return false;
    }

    private void dispatchOverlayAction(String action) {
        Intent i = new Intent(this, PcOverlayService.class);
        i.setAction(action);
        startService(i);
    }

    public static boolean perform(int globalAction) {
        PcAccessibilityService svc = sInstance;
        if (svc == null) return false;
        return svc.performGlobalAction(globalAction);
    }

    public static boolean isConnected() {
        return sInstance != null;
    }
}
