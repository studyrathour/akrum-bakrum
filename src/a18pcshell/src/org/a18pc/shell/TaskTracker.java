package org.a18pc.shell;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks running and minimized tasks via privileged REAL_GET_TASKS so the
 * taskbar/dock shows live running dots, unpinned open apps, and restores
 * minimized windows via moveTaskToFront instead of relaunching them.
 */
final class TaskTracker {
    static final class Entry {
        final int taskId;
        final String pkg;
        final boolean focused;
        Entry(int taskId, String pkg, boolean focused) {
            this.taskId = taskId;
            this.pkg = pkg;
            this.focused = focused;
        }
    }

    static final class Snapshot {
        final String topPkg;
        final boolean onDesktop;
        final Map<String, Entry> byPkg = new LinkedHashMap<>();

        Snapshot(String topPkg, boolean onDesktop) {
            this.topPkg = topPkg;
            this.onDesktop = onDesktop;
        }

        boolean sameAs(Snapshot other) {
            if (other == null) return false;
            if (onDesktop != other.onDesktop) return false;
            if (!java.util.Objects.equals(topPkg, other.topPkg)) return false;
            if (byPkg.size() != other.byPkg.size()) return false;
            for (Map.Entry<String, Entry> e : byPkg.entrySet()) {
                Entry o = other.byPkg.get(e.getKey());
                if (o == null || o.taskId != e.getValue().taskId || o.focused != e.getValue().focused) {
                    return false;
                }
            }
            return true;
        }
    }

    private TaskTracker() {}

    @SuppressWarnings("deprecation")
    static Snapshot poll(Context ctx) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return new Snapshot("", true);
        List<ActivityManager.RunningTaskInfo> tasks;
        try {
            tasks = am.getRunningTasks(25);
        } catch (RuntimeException ex) {
            Log.w("TaskTracker", "getRunningTasks unavailable", ex);
            return new Snapshot("", true);
        }
        if (tasks == null || tasks.isEmpty()) return new Snapshot("", true);

        String topPkg = "";
        boolean onDesktop = true;
        boolean foundTop = false;
        Snapshot snap = new Snapshot("", true);

        for (ActivityManager.RunningTaskInfo t : tasks) {
            ComponentName base = t.baseActivity != null ? t.baseActivity : t.topActivity;
            if (base == null) continue;
            String pkg = base.getPackageName();
            String cls = base.getClassName();
            if ("com.android.systemui".equals(pkg) || "android".equals(pkg)) continue;

            boolean isDesktopHome = "org.a18pc.shell".equals(pkg)
                    && cls != null && cls.endsWith(".DesktopHomeActivity");
            if (!foundTop) {
                foundTop = true;
                topPkg = isDesktopHome ? "" : pkg;
                onDesktop = isDesktopHome;
                snap = new Snapshot(topPkg, onDesktop);
            }
            if (isDesktopHome) continue;
            if ("org.a18pc.shell".equals(pkg) && cls != null && cls.endsWith(".StartMenuTriggerActivity")) {
                continue;
            }
            // Keep most recent taskId per package (first seen)
            if (!snap.byPkg.containsKey(pkg)) {
                boolean focused = !onDesktop && pkg.equals(topPkg);
                snap.byPkg.put(pkg, new Entry(t.taskId, pkg, focused));
            }
        }
        return snap;
    }

    static boolean restoreTask(Context ctx, int taskId) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return false;
            am.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_WITH_HOME);
            return true;
        } catch (RuntimeException ex) {
            Log.w("TaskTracker", "moveTaskToFront failed for task " + taskId, ex);
            return false;
        }
    }

    static List<String> unpinnedRunningPkgs(Snapshot snap, List<String> pinned) {
        List<String> out = new ArrayList<>();
        for (String pkg : snap.byPkg.keySet()) {
            if (!pinned.contains(pkg)) out.add(pkg);
        }
        return out;
    }

    static boolean closeTaskBestEffort(Context ctx, int taskId, Runnable fallbackHome) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                am.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_WITH_HOME);
            }
        } catch (Throwable ignored) {}
        if (fallbackHome != null) fallbackHome.run();
        return true;
    }

    static Intent appInfoIntent(String pkg) {
        return new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:" + pkg));
    }
}
