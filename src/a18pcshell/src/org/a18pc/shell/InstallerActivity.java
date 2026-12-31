package org.a18pc.shell;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * VeeraOS System Manager (Material 3 Expressive):
 * - Tab 0: Install OS (GPT layout preview, confirmation dialog, live progress bar)
 * - Tab 1: Disk Manager (disk & partition inspection with proportional bars)
 * - Tab 2: Updates (A/B slot cards, local OTA check, ZIP/dir apply, switch slot, rollback)
 * - Tab 3: Add-ons (auto-scan Downloads, APK/ZIP install, toggle, clean uninstall)
 * - Tab 4: Logs & Report (live logcat/crash/dmesg/installer viewer, report collector, feedback form)
 */
public final class InstallerActivity extends Activity {
    private static final int TAB_INSTALL = 0;
    private static final int TAB_DISKS = 1;
    private static final int TAB_UPDATES = 2;
    private static final int TAB_ADDONS = 3;
    private static final int TAB_LOGS = 4;

    private int activeTab = TAB_INSTALL;
    private String selectedDisk = "";
    private int selectedSysGib = 10;
    private String busyLabel = "";
    private int progressPct = 0;
    private String progressStep = "";
    private String progressDetail = "";
    private String lastLog = "";
    private String activeLogSource = "system";
    private String logViewerText = "Tap a log source above to load live diagnostics.";
    private String feedbackCategory = "Bug";
    private boolean attachReport = true;
    private String draftTitle = "";
    private String draftMessage = "";
    private String draftUpdatePath = "/sdcard/VeeraOS/Updates";
    private String draftAddonPath = "";
    private String draftLogEndpoint = "";
    private boolean logConsent = false;
    private boolean installComplete = false;

    private final List<DiskEntry> disks = new ArrayList<>();
    private final Map<String, String> statusMap = new HashMap<>();
    private final List<AddonEntry> addons = new ArrayList<>();
    private final List<String[]> updatePkgs = new ArrayList<>();      // [kind, path, size, label]
    private final List<String[]> addonCandidates = new ArrayList<>(); // [path, name, size]
    private final List<String[]> reports = new ArrayList<>();         // [name, size, path]
    private final List<String[]> feedbacks = new ArrayList<>();       // [id, ts, cat, title, path]

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView logView;
    private TextView statusBanner;
    private ProgressStrip progressStrip;
    private TextView progressText;

    private static final class DiskEntry {
        String dev, size, model;
        long sizeMb;
        boolean removable;
        final List<String[]> parts = new ArrayList<>(); // [dev, size, fs, label]
    }

    private static final class AddonEntry {
        String id, name, kind, size, pkg;
        boolean enabled;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyPageExtra(getIntent());
        render();
        refreshAll();
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (applyPageExtra(intent)) {
            render();
        }
    }

    private boolean applyPageExtra(android.content.Intent intent) {
        String page = intent != null ? intent.getStringExtra("page") : null;
        if (page == null) return false;
        if ("install".equals(page)) activeTab = TAB_INSTALL;
        else if ("disks".equals(page)) activeTab = TAB_DISKS;
        else if ("updates".equals(page)) activeTab = TAB_UPDATES;
        else if ("addons".equals(page)) activeTab = TAB_ADDONS;
        else if ("logs".equals(page) || "report".equals(page) || "feedback".equals(page)) activeTab = TAB_LOGS;
        else return false;
        return true;
    }

    private File reqFile() { return new File(getFilesDir(), "installer_req"); }
    private File logFile() { return new File(getFilesDir(), "installer_log"); }
    private File doneFile() { return new File(getFilesDir(), "installer_done"); }
    private File feedbackPayloadFile() { return new File(getFilesDir(), "feedback_payload.txt"); }

    private void runCmd(String cmd, String label, Runnable onDone) {
        try {
            if (doneFile().exists()) doneFile().delete();
            try (FileOutputStream fos = new FileOutputStream(reqFile())) {
                fos.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
            }
            busyLabel = label;
            if (cmd.startsWith("install ") || cmd.startsWith("update-apply ") || cmd.startsWith("report-collect") || cmd.startsWith("report-push")) {
                progressPct = 4;
                progressStep = "Starting";
                progressDetail = label;
            }
            updateLiveChrome();
            pollDone(onDone);
        } catch (Throwable e) {
            busyLabel = "";
            Toast.makeText(this, "Engine error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            render();
        }
    }

    private void pollDone(Runnable onDone) {
        handler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            String log = readFile(logFile());
            lastLog = log;
            parseProgress(log);
            updateLiveChrome();
            if (doneFile().exists()) {
                busyLabel = "";
                if (onDone != null) onDone.run();
                render();
            } else {
                pollDone(onDone);
            }
        }, 650L);
    }

    private void updateLiveChrome() {
        if (logView != null && !lastLog.isEmpty()) {
            logView.setText(filterNonProgress(lastLog));
        }
        if (statusBanner != null) {
            statusBanner.setText(busyLabel.isEmpty()
                    ? "Independent GPT installer · A/B slot updates · Add-ons · System Report & Feedback"
                    : busyLabel);
        }
        if (progressStrip != null) progressStrip.setProgress(progressPct / 100f);
        if (progressText != null && !progressStep.isEmpty()) {
            progressText.setText(progressPct + "% · " + progressStep + " — " + progressDetail);
        }
    }

    private String filterNonProgress(String raw) {
        StringBuilder sb = new StringBuilder();
        for (String line : raw.split("\n")) {
            if (line.startsWith("PROGRESS|")) continue;
            sb.append(line).append('\n');
        }
        String res = sb.toString().trim();
        return res.isEmpty() ? "Working…" : res;
    }

    private void parseProgress(String raw) {
        for (String line : raw.split("\n")) {
            if (line.startsWith("PROGRESS|")) {
                String[] p = line.split("\\|", 4);
                if (p.length >= 4) {
                    try { progressPct = Integer.parseInt(p[1].trim()); } catch (Throwable ignored) {}
                    progressStep = p[2].trim();
                    progressDetail = p[3].trim();
                }
            }
        }
    }

    private String readFile(File f) {
        if (!f.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Throwable ignored) {}
        return sb.toString().trim();
    }

    private void refreshAll() {
        if (!busyLabel.isEmpty()) return;
        runCmd("list-disks", "Scanning disks…", () -> {
            parseDisks(lastLog);
            runCmd("status", "Checking A/B slots…", () -> {
                parseStatus(lastLog);
                runCmd("addon-list", "Loading add-ons…", () -> {
                    parseAddons(lastLog);
                    runCmd("report-list", "Checking saved reports…", () -> {
                        parseReports(lastLog);
                        runCmd("feedback-list", "Loading feedback history…", () -> parseFeedbacks(lastLog));
                    });
                });
            });
        });
    }

    private void parseDisks(String out) {
        disks.clear();
        DiskEntry cur = null;
        for (String line : out.split("\n")) {
            if (line.startsWith("DISK|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 4) {
                    cur = new DiskEntry();
                    cur.dev = p[1];
                    cur.size = p[2];
                    cur.sizeMb = parseMb(p[2]);
                    cur.model = p[3];
                    cur.removable = p.length >= 5 && "1".equals(p[4]);
                    disks.add(cur);
                    if (selectedDisk.isEmpty()) selectedDisk = cur.dev;
                }
            } else if (line.startsWith("PART|") && cur != null) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 5) cur.parts.add(new String[]{p[1], p[2], p[3], p[4]});
            }
        }
    }

    private long parseMb(String s) {
        try {
            return Long.parseLong(s.replaceAll("[^0-9]", ""));
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private String formatSize(long mb) {
        if (mb >= 1024) {
            return String.format(java.util.Locale.US, "%.1f GiB", mb / 1024.0);
        }
        return mb + " MiB";
    }

    private void parseStatus(String out) {
        statusMap.clear();
        for (String line : out.split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0 && !line.startsWith("PROGRESS|")) {
                statusMap.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
    }

    private void parseAddons(String out) {
        addons.clear();
        for (String line : out.split("\n")) {
            if (line.startsWith("ADDON|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 5) {
                    AddonEntry a = new AddonEntry();
                    a.id = p[1];
                    a.name = p[2];
                    a.kind = p[3];
                    a.enabled = "1".equals(p[4]);
                    a.size = p.length >= 6 ? p[5] : "-";
                    a.pkg = p.length >= 7 ? p[6] : "";
                    addons.add(a);
                }
            }
        }
    }

    private void parseUpdateCheck(String out) {
        updatePkgs.clear();
        for (String line : out.split("\n")) {
            if (line.startsWith("UPDATE_PKG|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 5) updatePkgs.add(new String[]{p[1], p[2], p[3], p[4]});
            }
        }
    }

    private void parseAddonScan(String out) {
        addonCandidates.clear();
        for (String line : out.split("\n")) {
            if (line.startsWith("ADDON_CANDIDATE|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 4) addonCandidates.add(new String[]{p[1], p[2], p[3]});
            }
        }
    }

    private void parseReports(String out) {
        reports.clear();
        for (String line : out.split("\n")) {
            if (line.startsWith("REPORT|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 4) reports.add(new String[]{p[1], p[2], p[3]});
            }
        }
    }

    private void parseFeedbacks(String out) {
        feedbacks.clear();
        for (String line : out.split("\n")) {
            if (line.startsWith("FEEDBACK|")) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 6) feedbacks.add(new String[]{p[1], p[2], p[3], p[4], p[5]});
            }
        }
    }

    private void render() {
        PcTheme t = PcTheme.of(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(t.low);
        sv.setFillViewport(true);

        FrameLayout outer = new FrameLayout(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        int pad = PcTheme.dp(this, 24);
        sheet.setPadding(pad, PcTheme.dp(this, 22), pad, pad);
        sheet.setBackground(PcTheme.roundedRect(t.surface, PcTheme.dp(this, 32), t.stroke, PcTheme.dp(this, 1)));

        int maxW = Math.min(getResources().getDisplayMetrics().widthPixels - PcTheme.dp(this, 28),
                PcTheme.dp(this, 960));
        outer.addView(sheet, new FrameLayout.LayoutParams(
                maxW, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        outer.setPadding(0, PcTheme.dp(this, 16), 0, PcTheme.dp(this, 24));
        sv.addView(outer);
        setContentView(sv);

        // Header row
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView badge = txt("VEERAOS · SYSTEM MANAGER", 10.5f, t.accent, 600);
        badge.setLetterSpacing(0.08f);
        badge.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 4), PcTheme.dp(this, 12), PcTheme.dp(this, 4));
        badge.setBackground(PcTheme.roundedRect(PcTheme.mix(t.accent, t.surface, t.dark ? 0.24f : 0.16f), PcTheme.dp(this, 14)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.bottomMargin = PcTheme.dp(this, 8);
        titleCol.addView(badge, blp);
        titleCol.addView(txt("VeeraOS Installer & System Manager", 23, t.ink, 600));
        statusBanner = txt(busyLabel.isEmpty()
                        ? "Independent GPT installer · A/B slot updates · Add-ons · System Report & Feedback"
                        : busyLabel,
                12f, busyLabel.isEmpty() ? t.dim : t.accent, 500);
        titleCol.addView(statusBanner, lm(0, 4, 0, 0));
        head.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(pillBtn("Refresh", false, t, this::refreshAll));
        sheet.addView(head, lm(0, 0, 0, 14));

        // Connected M3E 5-tab bar
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        int tp = PcTheme.dp(this, 4);
        tabs.setPadding(tp, tp, tp, tp);
        tabs.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 24)));
        String[] names = {"Install OS", "Disk Manager", "Updates (A/B)", "Add-ons", "Logs & Report"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView tv = txt(names[i], 12f, activeTab == i ? t.onAccent : t.dim, activeTab == i ? 600 : 500);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setPadding(PcTheme.dp(this, 10), PcTheme.dp(this, 10), PcTheme.dp(this, 10), PcTheme.dp(this, 10));
            tv.setBackground(PcTheme.roundedRect(activeTab == i ? t.accent : Color.TRANSPARENT, PcTheme.dp(this, 20)));
            tv.setOnClickListener(v -> { activeTab = idx; render(); });
            tabs.addView(tv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        sheet.addView(tabs, lm(0, 0, 0, 16));

        // Global live progress banner when an operation with progress is active/complete
        if (progressPct > 0 && (!busyLabel.isEmpty() || progressPct == 100)) {
            LinearLayout progCard = card(t, 20);
            progressText = txt(progressPct + "% · " + progressStep + " — " + progressDetail, 12f, t.accent, 600);
            progCard.addView(progressText, lm(0, 0, 0, 8));
            progressStrip = new ProgressStrip(this, t.high, t.accent);
            progressStrip.setProgress(progressPct / 100f);
            progCard.addView(progressStrip, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 8)));
            sheet.addView(progCard, lm(0, 0, 0, 14));
        } else {
            progressStrip = null;
            progressText = null;
        }

        if (activeTab == TAB_INSTALL) renderInstall(sheet, t);
        else if (activeTab == TAB_DISKS) renderDisks(sheet, t);
        else if (activeTab == TAB_UPDATES) renderUpdates(sheet, t);
        else if (activeTab == TAB_ADDONS) renderAddons(sheet, t);
        else renderLogsAndReport(sheet, t);

        // Compact console output card (hidden on Logs tab where we show the full viewer)
        if (activeTab != TAB_LOGS) {
            LinearLayout logCard = card(t, 20);
            logCard.addView(txt("Operation Console", 11.5f, t.dim, 600), lm(0, 0, 0, 6));
            logView = txt(lastLog.isEmpty() ? "Ready." : filterNonProgress(lastLog), 10.5f, t.ink, 400);
            logView.setTypeface(Typeface.MONOSPACE);
            logCard.addView(logView);
            sheet.addView(logCard, lm(0, 14, 0, 0));
        } else {
            logView = null;
        }
    }

    private void renderInstall(LinearLayout parent, PcTheme t) {
        LinearLayout c = card(t, 26);
        c.addView(txt("1. Select Target Disk", 16, t.ink, 600));
        c.addView(txt("Choose the drive where VeeraOS will be installed. All existing data on the selected disk will be erased.",
                12f, t.dim, 400), lm(0, 4, 0, 12));

        DiskEntry selectedObj = null;
        if (disks.isEmpty()) {
            c.addView(txt("No writable disks detected yet. Tap Refresh to scan hardware.", 12.5f, t.dim, 400), lm(0, 0, 0, 12));
        } else {
            for (DiskEntry d : disks) {
                boolean sel = d.dev.equals(selectedDisk);
                if (sel) selectedObj = d;
                boolean tooSmall = d.sizeMb > 0 && d.sizeMb < (selectedSysGib + 2) * 1024L;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 12), PcTheme.dp(this, 14), PcTheme.dp(this, 12));
                row.setBackground(PcTheme.roundedRect(
                        sel ? PcTheme.mix(t.accent, t.surface, t.dark ? 0.22f : 0.14f) : t.high,
                        PcTheme.dp(this, sel ? 22 : 16),
                        sel ? t.accent : Color.TRANSPARENT, PcTheme.dp(this, sel ? 2 : 0)));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                String tag = d.removable ? " · Removable" : "";
                col.addView(txt(d.dev + "  (" + formatSize(d.sizeMb) + ")" + tag, 14, t.ink, 600));
                String warn = tooSmall ? " · Too small for " + selectedSysGib + " GiB system" : "";
                col.addView(txt(d.model + " · " + d.parts.size() + " partition(s)" + warn,
                        11.5f, tooSmall ? 0xFFF28B82 : t.dim, tooSmall ? 600 : 400));
                row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView st = txt(sel ? "✓ Target" : "Select", 11.5f, sel ? t.onAccent : t.dim, 600);
                st.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 6), PcTheme.dp(this, 12), PcTheme.dp(this, 6));
                st.setBackground(PcTheme.roundedRect(sel ? t.accent : PcTheme.mix(t.ink, t.high, 0.08f), PcTheme.dp(this, 14)));
                row.addView(st);
                row.setOnClickListener(v -> { selectedDisk = d.dev; render(); });
                c.addView(row, lm(0, 0, 0, 8));
            }
        }

        // System partition size selector
        c.addView(txt("2. System A/B Partition Size", 14.5f, t.ink, 600), lm(0, 10, 0, 6));
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] sizes = {8, 10, 12, 16};
        for (int s : sizes) {
            boolean active = selectedSysGib == s;
            TextView chip = txt(s + " GiB", 12f, active ? t.onAccent : t.ink, 600);
            chip.setPadding(PcTheme.dp(this, 16), PcTheme.dp(this, 8), PcTheme.dp(this, 16), PcTheme.dp(this, 8));
            chip.setBackground(PcTheme.roundedRect(active ? t.accent : t.high, PcTheme.dp(this, 18)));
            chip.setOnClickListener(v -> { selectedSysGib = s; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = PcTheme.dp(this, 8);
            sizeRow.addView(chip, lp);
        }
        c.addView(sizeRow, lm(0, 0, 0, 14));

        // Visual GPT partition layout preview
        long totalMb = selectedObj != null ? selectedObj.sizeMb : 16384;
        long dataMb = Math.max(0, totalMb - 514 - selectedSysGib * 1024L);
        c.addView(txt("3. Planned GPT Partition Layout", 14.5f, t.ink, 600), lm(0, 0, 0, 6));
        PartitionBarView bar = new PartitionBarView(this, new int[]{
                0xFF6B7280, 0xFFF59E0B, t.accent, 0xFF10B981
        }, new float[]{0.04f, 0.10f, 0.52f, 0.34f});
        c.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, PcTheme.dp(this, 18)));
        c.addView(txt("■ BIOS Boot (2 MiB)    ■ EFI FAT32 (512 MiB)    ■ System A/B ext4 ("
                        + selectedSysGib + " GiB)    ■ User Data ext4 (~" + formatSize(dataMb) + ")",
                11f, t.dim, 500), lm(0, 6, 0, 14));

        if (installComplete) {
            LinearLayout okBox = new LinearLayout(this);
            okBox.setOrientation(LinearLayout.VERTICAL);
            okBox.setPadding(PcTheme.dp(this, 16), PcTheme.dp(this, 12), PcTheme.dp(this, 16), PcTheme.dp(this, 12));
            okBox.setBackground(PcTheme.roundedRect(0x2210B981, PcTheme.dp(this, 18), 0xFF10B981, PcTheme.dp(this, 1)));
            okBox.addView(txt("✓ Installation Complete!", 14f, 0xFF10B981, 600));
            okBox.addView(txt("Remove the live ISO/USB and boot UEFI from your installed disk. The VeeraOS Beta notice will appear on first boot.",
                    12f, t.ink, 400), lm(0, 4, 0, 0));
            c.addView(okBox, lm(0, 0, 0, 12));
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.addView(pillBtn(
                busyLabel.isEmpty()
                        ? "Install VeeraOS to " + (selectedDisk.isEmpty() ? "disk" : selectedDisk)
                        : "Installing…",
                true, t, this::confirmAndInstall));
        c.addView(actions);
        parent.addView(c);
    }

    private void confirmAndInstall() {
        if (selectedDisk.isEmpty() || !busyLabel.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("Erase disk & install VeeraOS?")
                .setMessage("This will erase ALL partitions and data on " + selectedDisk
                        + " and create a new GPT layout:\n\n"
                        + "• BIOS Boot: 2 MiB (EF02)\n"
                        + "• EFI System: 512 MiB (FAT32)\n"
                        + "• VeeraOS System A/B: " + selectedSysGib + " GiB (ext4)\n"
                        + "• Persistent User Data: Remaining space (ext4)\n\n"
                        + "Continue?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Erase & Install", (d, w) -> {
                    installComplete = false;
                    runCmd("install " + selectedDisk + " " + selectedSysGib,
                            "Installing VeeraOS onto " + selectedDisk + "…",
                            () -> {
                                if (lastLog.contains("INSTALL_COMPLETE")) {
                                    installComplete = true;
                                }
                                refreshAll();
                            });
                })
                .show();
    }

    private void renderDisks(LinearLayout parent, PcTheme t) {
        LinearLayout c = card(t, 26);
        c.addView(txt("Disks & Partitions", 16, t.ink, 600), lm(0, 0, 0, 10));
        if (disks.isEmpty()) {
            c.addView(txt("No disks detected yet. Tap Refresh.", 12.5f, t.dim, 400));
        }
        int[] palette = {0xFF6B7280, 0xFFF59E0B, t.accent, 0xFF10B981, 0xFF8B5CF6};
        for (DiskEntry d : disks) {
            LinearLayout dc = new LinearLayout(this);
            dc.setOrientation(LinearLayout.VERTICAL);
            dc.setPadding(PcTheme.dp(this, 16), PcTheme.dp(this, 14), PcTheme.dp(this, 16), PcTheme.dp(this, 14));
            dc.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 20)));
            dc.addView(txt(d.dev + "  •  " + formatSize(d.sizeMb) + "  •  " + d.model, 14f, t.ink, 600));

            if (!d.parts.isEmpty()) {
                int n = d.parts.size();
                int[] cols = new int[n];
                float[] ws = new float[n];
                for (int i = 0; i < n; i++) {
                    cols[i] = palette[i % palette.length];
                    ws[i] = Math.max(128f, parseMb(d.parts.get(i)[1]));
                }
                dc.addView(new PartitionBarView(this, cols, ws),
                        lm(0, 8, 0, 8));
                for (int i = 0; i < n; i++) {
                    String[] p = d.parts.get(i);
                    String lbl = p[3].isEmpty() ? "" : " [" + p[3] + "]";
                    dc.addView(txt("  ↳ " + p[0] + "  —  " + formatSize(parseMb(p[1])) + "  (" + p[2] + ")" + lbl,
                            12f, t.dim, 400), lm(0, 3, 0, 0));
                }
            } else {
                dc.addView(txt("  (Unpartitioned / raw disk)", 12f, t.dim, 400), lm(0, 6, 0, 0));
            }
            c.addView(dc, lm(0, 0, 0, 10));
        }
        parent.addView(c);
    }

    private void renderUpdates(LinearLayout parent, PcTheme t) {
        String active = statusMap.getOrDefault("ACTIVE_SLOT", "live");
        String prev = statusMap.getOrDefault("PREV_SLOT", "a");
        boolean slotAOk = "1".equals(statusMap.get("SLOT_A_PRESENT"));
        boolean slotBOk = "1".equals(statusMap.get("SLOT_B_PRESENT"));
        String persist = "1".equals(statusMap.get("DATA_PERSISTENT")) ? "Persistent ext4" : "Live tmpfs";
        String ver = statusMap.getOrDefault("VERSION", statusMap.getOrDefault("OS_VERSION", "VeeraOS Beta"));

        LinearLayout c = card(t, 26);
        c.addView(txt("A/B Update & Recovery System", 16, t.ink, 600));
        c.addView(txt(ver + "  ·  Storage: " + persist, 12f, t.dim, 400), lm(0, 4, 0, 12));

        // Side-by-side Slot A & Slot B cards
        LinearLayout slotRow = new LinearLayout(this);
        slotRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout slotACard = slotCard(t, "Slot A", "a".equals(active), slotAOk, () ->
                runCmd("update-switch a", "Switching boot slot to A…", this::refreshAll));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        alp.rightMargin = PcTheme.dp(this, 6);
        slotRow.addView(slotACard, alp);

        LinearLayout slotBCard = slotCard(t, "Slot B", "b".equals(active), slotBOk, () ->
                runCmd("update-switch b", "Switching boot slot to B…", this::refreshAll));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = PcTheme.dp(this, 6);
        slotRow.addView(slotBCard, blp);
        c.addView(slotRow, lm(0, 0, 0, 14));

        // Local update check
        LinearLayout checkRow = new LinearLayout(this);
        checkRow.setOrientation(LinearLayout.HORIZONTAL);
        checkRow.setGravity(Gravity.CENTER_VERTICAL);
        checkRow.addView(txt("Local Update Package (folder or .zip)", 13.5f, t.ink, 600),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        checkRow.addView(pillBtn("Check for Updates", false, t, () ->
                runCmd("update-check", "Scanning update folders…", () -> parseUpdateCheck(lastLog))));
        c.addView(checkRow, lm(0, 0, 0, 8));

        if (!updatePkgs.isEmpty()) {
            for (String[] pkg : updatePkgs) {
                LinearLayout pr = new LinearLayout(this);
                pr.setOrientation(LinearLayout.HORIZONTAL);
                pr.setGravity(Gravity.CENTER_VERTICAL);
                pr.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 8), PcTheme.dp(this, 12), PcTheme.dp(this, 8));
                pr.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 14)));
                pr.addView(txt(pkg[3] + " · " + pkg[1] + " (" + pkg[2] + ")", 11.5f, t.ink, 500),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                pr.addView(pillBtn("Select", false, t, () -> { draftUpdatePath = pkg[1]; render(); }));
                c.addView(pr, lm(0, 0, 0, 6));
            }
        }

        EditText pathInput = styledInput(t, draftUpdatePath, "/sdcard/VeeraOS/Updates or update.zip");
        c.addView(pathInput, lm(0, 4, 0, 12));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(pillBtn("Apply to Inactive Slot", true, t, () -> {
            if (!busyLabel.isEmpty()) return;
            draftUpdatePath = pathInput.getText().toString().trim();
            runCmd("update-apply " + draftUpdatePath, "Applying A/B update…", this::refreshAll);
        }));
        View gap = new View(this);
        row.addView(gap, new LinearLayout.LayoutParams(PcTheme.dp(this, 10), 1));
        row.addView(pillBtn("Roll Back to Slot " + prev.toUpperCase(), false, t, () -> {
            if (!busyLabel.isEmpty()) return;
            runCmd("update-rollback", "Rolling back active slot…", this::refreshAll);
        }));
        c.addView(row);
        parent.addView(c);
    }

    private LinearLayout slotCard(PcTheme t, String label, boolean active, boolean present, Runnable onSwitch) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 12), PcTheme.dp(this, 14), PcTheme.dp(this, 12));
        c.setBackground(PcTheme.roundedRect(
                active ? PcTheme.mix(t.accent, t.surface, t.dark ? 0.22f : 0.14f) : t.high,
                PcTheme.dp(this, 20),
                active ? t.accent : t.stroke, PcTheme.dp(this, active ? 2 : 1)));
        c.addView(txt(label, 14.5f, t.ink, 600));
        c.addView(txt(active ? "ACTIVE SLOT" : (present ? "Ready (Inactive)" : "Empty"),
                11.5f, active ? t.accent : t.dim, 600), lm(0, 2, 0, 8));
        if (!active && present) {
            c.addView(pillBtn("Set Active", false, t, onSwitch));
        }
        return c;
    }

    private void renderAddons(LinearLayout parent, PcTheme t) {
        LinearLayout c = card(t, 26);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(txt("Modular Add-ons", 16, t.ink, 600),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(pillBtn("Scan Downloads", false, t, () ->
                runCmd("addon-scan", "Scanning for add-ons…", () -> parseAddonScan(lastLog))));
        c.addView(top, lm(0, 0, 0, 4));
        c.addView(txt("Install optional .apk or .zip add-ons stored under /data/a18pc/addons/ or /sdcard/VeeraOS/Addons/.",
                12f, t.dim, 400), lm(0, 0, 0, 12));

        if (!addonCandidates.isEmpty()) {
            c.addView(txt("Detected Packages", 12.5f, t.accent, 600), lm(0, 0, 0, 6));
            for (String[] cand : addonCandidates) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 8), PcTheme.dp(this, 12), PcTheme.dp(this, 8));
                row.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 14)));
                row.addView(txt(cand[1] + " (" + cand[2] + ")", 12f, t.ink, 500),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(pillBtn("Install", true, t, () ->
                        runCmd("addon-install " + cand[0], "Installing " + cand[1] + "…", this::refreshAll)));
                c.addView(row, lm(0, 0, 0, 6));
            }
            c.addView(new View(this), lm(0, 6, 0, 0));
        }

        EditText addonPath = styledInput(t, draftAddonPath, "/sdcard/Download/addon.apk or module.zip");
        c.addView(addonPath, lm(0, 0, 0, 10));

        LinearLayout addRow = new LinearLayout(this);
        addRow.addView(pillBtn("Install Add-on", true, t, () -> {
            draftAddonPath = addonPath.getText().toString().trim();
            if (draftAddonPath.isEmpty() || !busyLabel.isEmpty()) return;
            runCmd("addon-install " + draftAddonPath, "Installing add-on…", this::refreshAll);
        }));
        c.addView(addRow, lm(0, 0, 0, 16));

        c.addView(txt("Installed Add-ons (" + addons.size() + ")", 13.5f, t.ink, 600), lm(0, 0, 0, 8));
        if (addons.isEmpty()) {
            c.addView(txt("No add-ons installed yet. Drop an .apk or .zip in /sdcard/VeeraOS/Addons/ and tap Scan Downloads.",
                    12f, t.dim, 400));
        } else {
            for (AddonEntry a : addons) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 10), PcTheme.dp(this, 14), PcTheme.dp(this, 10));
                row.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 18)));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(txt(a.name, 13.5f, t.ink, 600));
                String sub = a.kind.toUpperCase() + " · " + a.size + " · " + (a.enabled ? "Enabled" : "Disabled");
                if (!a.pkg.isEmpty()) sub += " · " + a.pkg;
                col.addView(txt(sub, 11f, t.dim, 400));
                row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(pillBtn(a.enabled ? "Disable" : "Enable", a.enabled, t, () ->
                        runCmd("addon-toggle " + a.id + " " + (a.enabled ? "0" : "1"), "Updating add-on…", this::refreshAll)));
                View g = new View(this);
                row.addView(g, new LinearLayout.LayoutParams(PcTheme.dp(this, 6), 1));
                row.addView(pillBtn("Remove", false, t, () ->
                        runCmd("addon-remove " + a.id, "Removing add-on…", this::refreshAll)));
                c.addView(row, lm(0, 0, 0, 8));
            }
        }
        parent.addView(c);
    }

    private void renderLogsAndReport(LinearLayout parent, PcTheme t) {
        // 1. System Diagnostic Report card
        LinearLayout repCard = card(t, 26);
        repCard.addView(txt("System Diagnostic Report", 16, t.ink, 600));
        repCard.addView(txt("Collects VeeraOS version, kernel, slot state, disks, memory, packages, add-ons, logcat, crash buffer & dmesg into /sdcard/VeeraOS/Reports/.",
                12f, t.dim, 400), lm(0, 4, 0, 12));

        LinearLayout repActions = new LinearLayout(this);
        repActions.setOrientation(LinearLayout.HORIZONTAL);
        repActions.addView(pillBtn("Collect Full Report", true, t, () ->
                runCmd("report-collect", "Collecting diagnostic report…", () ->
                        runCmd("report-list", "Refreshing reports…", () -> parseReports(lastLog)))));
        View rg = new View(this);
        repActions.addView(rg, new LinearLayout.LayoutParams(PcTheme.dp(this, 10), 1));
        repActions.addView(pillBtn("Copy Summary", false, t, () -> {
            String summary = "VeeraOS Diagnostic Summary\n"
                    + "OS: " + statusMap.getOrDefault("OS_VERSION", "VeeraOS Beta") + "\n"
                    + "Kernel: " + statusMap.getOrDefault("KERNEL", "unknown") + "\n"
                    + "Slot: " + statusMap.getOrDefault("ACTIVE_SLOT", "live") + "\n"
                    + "Disks: " + disks.size() + " | Add-ons: " + addons.size() + "\n"
                    + "Reports saved: " + reports.size();
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("VeeraOS Report", summary));
            Toast.makeText(this, "Summary copied to clipboard", Toast.LENGTH_SHORT).show();
        }));
        repCard.addView(repActions, lm(0, 0, 0, 10));

        if (!reports.isEmpty()) {
            repCard.addView(txt("Saved Reports (" + reports.size() + ")", 12f, t.accent, 600), lm(0, 4, 0, 4));
            for (int i = 0; i < Math.min(4, reports.size()); i++) {
                String[] r = reports.get(i);
                repCard.addView(txt("• " + r[0] + " (" + r[1] + ")", 11.5f, t.dim, 400), lm(0, 2, 0, 0));
            }
        }
        parent.addView(repCard, lm(0, 0, 0, 12));

        // 1b. Cloud Log Recorder & Explicit User Consent (Vercel)
        LinearLayout cloudCard = card(t, 26);
        cloudCard.addView(txt("Support & Cloud Log Recorder (Vercel)", 16, t.ink, 600));
        cloudCard.addView(txt("Opt-in only. Nothing is sent without your consent. When enabled, you can send device details, OS/OTA/add-on status, logcat, crash buffer & dmesg to improve VeeraOS and get support.",
                12f, t.dim, 400), lm(0, 4, 0, 10));

        LinearLayout consentRow = new LinearLayout(this);
        consentRow.setOrientation(LinearLayout.HORIZONTAL);
        consentRow.setGravity(Gravity.CENTER_VERTICAL);
        consentRow.addView(txt("I agree to share diagnostic logs & device details", 12.5f, t.ink, 500),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch consentSw = new Switch(this);
        consentSw.setChecked(logConsent);
        consentSw.setOnCheckedChangeListener((b, v) -> {
            logConsent = v;
            runCmd("set-log-consent " + (v ? "1" : "0"), v ? "Saving consent…" : "Revoking consent…", null);
        });
        consentRow.addView(consentSw);
        cloudCard.addView(consentRow, lm(0, 0, 0, 10));

        EditText epIn = styledInput(t, draftLogEndpoint, "https://<your-logrecorder>.vercel.app");
        cloudCard.addView(epIn, lm(0, 0, 0, 10));

        LinearLayout cloudActions = new LinearLayout(this);
        cloudActions.setOrientation(LinearLayout.HORIZONTAL);
        cloudActions.addView(pillBtn("Save URL", false, t, () -> {
            draftLogEndpoint = epIn.getText().toString().trim();
            if (draftLogEndpoint.isEmpty()) {
                Toast.makeText(this, "Enter your Vercel Log Recorder URL first", Toast.LENGTH_SHORT).show();
                return;
            }
            runCmd("set-log-endpoint " + draftLogEndpoint, "Saving Log Recorder URL…", null);
        }));
        View cg = new View(this);
        cloudActions.addView(cg, new LinearLayout.LayoutParams(PcTheme.dp(this, 10), 1));
        cloudActions.addView(pillBtn("Consent & Push Report", true, t, () -> {
            draftLogEndpoint = epIn.getText().toString().trim();
            if (draftLogEndpoint.isEmpty()) {
                Toast.makeText(this, "Enter your Vercel Log Recorder URL first", Toast.LENGTH_SHORT).show();
                return;
            }
            Runnable doPush = () -> runCmd("set-log-consent 1", "Saving consent…", () ->
                    runCmd("set-log-endpoint " + draftLogEndpoint, "Saving URL…", () ->
                            runCmd("report-push VeeraOS_User_Report", "Pushing report to Vercel…", null)));
            if (!logConsent) {
                new android.app.AlertDialog.Builder(this)
                        .setTitle("Send diagnostic logs & device details?")
                        .setMessage("This sends your VeeraOS version, hardware model, kernel, OTA/add-on state, logcat, crash buffer, and dmesg to:\n\n" + draftLogEndpoint + "\n\nUsed strictly to improve VeeraOS and help debug reported issues.")
                        .setNegativeButton("Decline", null)
                        .setPositiveButton("Agree & Send", (d, w) -> {
                            logConsent = true;
                            doPush.run();
                        })
                        .show();
            } else {
                doPush.run();
            }
        }));
        cloudCard.addView(cloudActions);
        parent.addView(cloudCard, lm(0, 0, 0, 12));

        // 2. Send Feedback card
        LinearLayout fbCard = card(t, 26);
        fbCard.addView(txt("Send Feedback / Bug Report", 16, t.ink, 600));
        fbCard.addView(txt("Saved locally to /sdcard/VeeraOS/Feedback/ as structured JSON with optional attached diagnostic report.",
                12f, t.dim, 400), lm(0, 4, 0, 10));

        LinearLayout cats = new LinearLayout(this);
        cats.setOrientation(LinearLayout.HORIZONTAL);
        String[] catList = {"Bug", "UI / Design", "Installer", "Performance", "Idea"};
        for (String cat : catList) {
            boolean active = cat.equals(feedbackCategory);
            TextView chip = txt(cat, 11.5f, active ? t.onAccent : t.ink, 600);
            chip.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 6), PcTheme.dp(this, 12), PcTheme.dp(this, 6));
            chip.setBackground(PcTheme.roundedRect(active ? t.accent : t.high, PcTheme.dp(this, 16)));
            chip.setOnClickListener(v -> { feedbackCategory = cat; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = PcTheme.dp(this, 6);
            cats.addView(chip, lp);
        }
        fbCard.addView(cats, lm(0, 0, 0, 10));

        EditText titleIn = styledInput(t, draftTitle, "Short title (e.g., Sound crackling after wake)");
        fbCard.addView(titleIn, lm(0, 0, 0, 8));

        EditText msgIn = styledInput(t, draftMessage, "Describe what happened and how to reproduce it…");
        msgIn.setMinLines(3);
        msgIn.setGravity(Gravity.TOP | Gravity.START);
        fbCard.addView(msgIn, lm(0, 0, 0, 8));

        LinearLayout attRow = new LinearLayout(this);
        attRow.setOrientation(LinearLayout.HORIZONTAL);
        attRow.setGravity(Gravity.CENTER_VERTICAL);
        attRow.addView(txt("Attach fresh system diagnostic report (.tar.gz)", 12.5f, t.ink, 500),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(attachReport);
        sw.setOnCheckedChangeListener((b, v) -> attachReport = v);
        attRow.addView(sw);
        fbCard.addView(attRow, lm(0, 0, 0, 10));

        fbCard.addView(pillBtn("Submit Feedback", true, t, () -> {
            draftTitle = titleIn.getText().toString().trim();
            draftMessage = msgIn.getText().toString().trim();
            if (draftTitle.isEmpty() && draftMessage.isEmpty()) {
                Toast.makeText(this, "Please enter a title or description", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                String payload = "CATEGORY=" + feedbackCategory + "\n"
                        + "TITLE=" + draftTitle + "\n"
                        + "ATTACH_REPORT=" + (attachReport ? "1" : "0") + "\n"
                        + "MESSAGE_BEGIN\n" + draftMessage + "\nMESSAGE_END\n";
                try (FileOutputStream fos = new FileOutputStream(feedbackPayloadFile())) {
                    fos.write(payload.getBytes(StandardCharsets.UTF_8));
                }
                runCmd("feedback-save " + feedbackPayloadFile().getAbsolutePath(),
                        "Saving feedback & report…", () -> {
                            draftTitle = "";
                            draftMessage = "";
                            Toast.makeText(this, "Feedback saved to /sdcard/VeeraOS/Feedback/", Toast.LENGTH_LONG).show();
                            runCmd("feedback-list", "Refreshing feedback list…", () -> parseFeedbacks(lastLog));
                        });
            } catch (Throwable e) {
                Toast.makeText(this, "Could not save feedback: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }), lm(0, 0, 0, 10));

        if (!feedbacks.isEmpty()) {
            fbCard.addView(txt("Recent Feedback (" + feedbacks.size() + ")", 12f, t.accent, 600), lm(0, 4, 0, 4));
            for (int i = 0; i < Math.min(4, feedbacks.size()); i++) {
                String[] f = feedbacks.get(i);
                fbCard.addView(txt("• [" + f[2] + "] " + f[3], 11.5f, t.dim, 400), lm(0, 2, 0, 0));
            }
        }
        parent.addView(fbCard, lm(0, 0, 0, 12));

        // 3. Live Log Viewer card
        LinearLayout logCard = card(t, 26);
        logCard.addView(txt("Live System Log Viewer", 16, t.ink, 600), lm(0, 0, 0, 8));
        LinearLayout srcRow = new LinearLayout(this);
        srcRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] srcs = {{"system", "System"}, {"crash", "Crash"}, {"kernel", "Kernel"}, {"installer", "Installer"}};
        for (String[] s : srcs) {
            boolean active = s[0].equals(activeLogSource);
            TextView chip = pillBtn(s[1], active, t, () -> {
                activeLogSource = s[0];
                runCmd("log-tail " + s[0], "Loading " + s[1] + " logs…", () -> logViewerText = filterNonProgress(lastLog));
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = PcTheme.dp(this, 8);
            srcRow.addView(chip, lp);
        }
        logCard.addView(srcRow, lm(0, 0, 0, 10));

        TextView mono = txt(logViewerText, 10.2f, t.ink, 400);
        mono.setTypeface(Typeface.MONOSPACE);
        mono.setPadding(PcTheme.dp(this, 12), PcTheme.dp(this, 10), PcTheme.dp(this, 12), PcTheme.dp(this, 10));
        mono.setBackground(PcTheme.roundedRect(t.low, PcTheme.dp(this, 14)));
        logCard.addView(mono);
        parent.addView(logCard);
    }

    private EditText styledInput(PcTheme t, String text, String hint) {
        EditText et = new EditText(this);
        et.setText(text);
        et.setHint(hint);
        et.setTextSize(13f);
        et.setTextColor(t.ink);
        et.setHintTextColor(t.dim);
        et.setPadding(PcTheme.dp(this, 14), PcTheme.dp(this, 11), PcTheme.dp(this, 14), PcTheme.dp(this, 11));
        et.setBackground(PcTheme.roundedRect(t.high, PcTheme.dp(this, 16), t.stroke, PcTheme.dp(this, 1)));
        return et;
    }

    private LinearLayout card(PcTheme t, int radiusDp) {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = PcTheme.dp(this, 18);
        ll.setPadding(p, p, p, p);
        ll.setBackground(PcTheme.roundedRect(t.container, PcTheme.dp(this, radiusDp), t.stroke, PcTheme.dp(this, 1)));
        return ll;
    }

    private TextView pillBtn(String label, boolean primary, PcTheme t, Runnable onClick) {
        TextView tv = txt(label, 12f, primary ? t.onAccent : t.ink, 600);
        tv.setPadding(PcTheme.dp(this, 16), PcTheme.dp(this, 9), PcTheme.dp(this, 16), PcTheme.dp(this, 9));
        tv.setBackground(PcTheme.roundedRect(primary ? t.accent : t.high, PcTheme.dp(this, 22)));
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

    private static final class ProgressStrip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        private final int track, fill;
        private float progress = 0f;

        ProgressStrip(Context ctx, int track, int fill) {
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
            float w = getWidth(), h = getHeight(), r = h / 2f;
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

    private static final class PartitionBarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private final float[] weights;

        PartitionBarView(Context ctx, int[] colors, float[] weights) {
            super(ctx);
            this.colors = colors;
            this.weights = weights;
            setMinimumHeight(PcTheme.dp(ctx, 14));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0 || weights.length == 0) return;
            float sum = 0f;
            for (float f : weights) sum += Math.max(0.01f, f);
            float x = 0f;
            float gap = PcTheme.dp(getContext(), 2);
            for (int i = 0; i < weights.length; i++) {
                float seg = (Math.max(0.01f, weights[i]) / sum) * w;
                paint.setColor(colors[i % colors.length]);
                float r = PcTheme.dp(getContext(), 5);
                c.drawRoundRect(new RectF(x, 0, Math.max(x + 4, x + seg - gap), h), r, r, paint);
                x += seg;
            }
        }
    }
}
