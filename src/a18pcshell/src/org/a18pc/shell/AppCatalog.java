package org.a18pc.shell;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One background package scan for Start and Search. Publish snapshots on the UI thread. */
final class AppCatalog {
    static final class App {
        final String pkg, label;
        final Intent intent;
        private final Drawable icon;

        App(ResolveInfo info, PackageManager pm) {
            pkg = info.activityInfo.packageName;
            label = info.loadLabel(pm).toString();
            intent = Intent.makeMainActivity(new android.content.ComponentName(pkg, info.activityInfo.name));
            icon = info.loadIcon(pm);
        }

        Drawable newIcon(Context ctx) {
            Drawable.ConstantState state = icon.getConstantState();
            return state == null ? icon : state.newDrawable(ctx.getResources()).mutate();
        }
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int generation;
    List<App> apps = new ArrayList<>();
    boolean ready;

    void refresh(Context ctx, Runnable changed) {
        int request = ++generation;
        PackageManager pm = ctx.getPackageManager();
        worker.execute(() -> {
            List<App> result = new ArrayList<>();
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                if (info.activityInfo == null || !info.activityInfo.exported || !info.activityInfo.enabled) continue;
                try {
                    result.add(new App(info, pm));
                } catch (RuntimeException ex) {
                    Log.w("AppCatalog", "Cannot load " + info.activityInfo.packageName, ex);
                }
            }
            result.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
            main.post(() -> {
                if (request != generation) return;
                apps = result;
                ready = true;
                changed.run();
            });
        });
    }

    void close() {
        generation++;
        worker.shutdownNow();
    }
}
