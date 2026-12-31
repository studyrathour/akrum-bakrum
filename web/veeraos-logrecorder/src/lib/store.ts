import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";

export type LogSeverity = "info" | "warn" | "error" | "critical";

export interface VeeraLogReport {
  id: string;
  receivedAt: string;
  source: string; // e.g. "installer", "ota", "addon", "feedback", "report", "system"
  severity: LogSeverity;
  osVersion: string;
  versionCode: number;
  buildDisplay: string;
  osMode: string;
  kernel: string;
  deviceModel: string;
  title: string;
  message: string;
  summary: string;
  logcat: string;
  crash: string;
  dmesg: string;
  otaState: string;
  addonsState: string;
}

const MAX_REPORTS = 200;
const MAX_FIELD_CHARS = 120_000;
const STORE_PATH = path.join(process.env.TMPDIR || "/tmp", "veeraos-logrecorder-store.json");

let memCache: VeeraLogReport[] | null = null;

function clamp(v: unknown, max = MAX_FIELD_CHARS): string {
  if (typeof v !== "string") return v == null ? "" : String(v).slice(0, max);
  return v.length > max ? v.slice(0, max) + "\n...[truncated]" : v;
}

function loadStore(): VeeraLogReport[] {
  if (memCache) return memCache;
  try {
    if (fs.existsSync(STORE_PATH)) {
      const raw = fs.readFileSync(STORE_PATH, "utf8");
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) {
        memCache = parsed as VeeraLogReport[];
        return memCache;
      }
    }
  } catch {
    // ignore corrupt temp cache
  }
  memCache = [];
  return memCache;
}

function saveStore(items: VeeraLogReport[]): void {
  memCache = items.slice(0, MAX_REPORTS);
  try {
    fs.writeFileSync(STORE_PATH, JSON.stringify(memCache), "utf8");
  } catch {
    // read-only fs fallback: keep in-memory cache
  }
}

export function normalizeSeverity(v: unknown): LogSeverity {
  const s = String(v ?? "info").toLowerCase();
  if (s === "critical" || s === "fatal") return "critical";
  if (s === "error" || s === "err") return "error";
  if (s === "warn" || s === "warning") return "warn";
  return "info";
}

export function createReport(input: Record<string, unknown>): VeeraLogReport {
  const items = loadStore();
  const id = `vr_${Date.now().toString(36)}_${crypto.randomBytes(3).toString("hex")}`;
  const vcRaw = Number(input.versionCode ?? input.version_code ?? 0);
  const report: VeeraLogReport = {
    id,
    receivedAt: new Date().toISOString(),
    source: clamp(input.source || "system", 48),
    severity: normalizeSeverity(input.severity),
    osVersion: clamp(input.osVersion || input.os_version || input.os || "VeeraOS", 120),
    versionCode: Number.isFinite(vcRaw) ? vcRaw : 0,
    buildDisplay: clamp(input.buildDisplay || input.build_display || "", 120),
    osMode: clamp(input.osMode || input.os_mode || "unknown", 32),
    kernel: clamp(input.kernel || "", 160),
    deviceModel: clamp(input.deviceModel || input.device_model || "VeeraOS PC", 120),
    title: clamp(input.title || "VeeraOS Log Report", 200),
    message: clamp(input.message || "", 12_000),
    summary: clamp(input.summary || "", 40_000),
    logcat: clamp(input.logcat || ""),
    crash: clamp(input.crash || ""),
    dmesg: clamp(input.dmesg || ""),
    otaState: clamp(input.otaState || input.ota_state || "", 12_000),
    addonsState: clamp(input.addonsState || input.addons_state || "", 12_000),
  };
  saveStore([report, ...items]);
  return report;
}

export function listReports(filters?: {
  severity?: string | null;
  source?: string | null;
  q?: string | null;
}): VeeraLogReport[] {
  let items = [...loadStore()];
  if (filters?.severity && filters.severity !== "all") {
    const sev = filters.severity.toLowerCase();
    items = items.filter((r) => r.severity === sev);
  }
  if (filters?.source && filters.source !== "all") {
    const src = filters.source.toLowerCase();
    items = items.filter((r) => r.source.toLowerCase() === src);
  }
  if (filters?.q && filters.q.trim()) {
    const needle = filters.q.trim().toLowerCase();
    items = items.filter((r) =>
      `${r.id} ${r.title} ${r.message} ${r.osVersion} ${r.buildDisplay} ${r.summary} ${r.crash}`.toLowerCase().includes(needle)
    );
  }
  return items;
}

export function getReport(id: string): VeeraLogReport | null {
  return loadStore().find((r) => r.id === id) ?? null;
}

export function deleteReport(id: string): boolean {
  const items = loadStore();
  const next = items.filter((r) => r.id !== id);
  if (next.length === items.length) return false;
  saveStore(next);
  return true;
}

export function formatReportText(r: VeeraLogReport): string {
  return [
    `========================================`,
    `VeeraOS Log Recorder Report: ${r.id}`,
    `Received : ${r.receivedAt}`,
    `Source   : ${r.source}`,
    `Severity : ${r.severity.toUpperCase()}`,
    `OS       : ${r.osVersion} (code ${r.versionCode})`,
    `Display  : ${r.buildDisplay}`,
    `Mode     : ${r.osMode}`,
    `Model    : ${r.deviceModel}`,
    `Kernel   : ${r.kernel}`,
    `Title    : ${r.title}`,
    `========================================`,
    ``,
    r.message ? `--- Message ---\n${r.message}\n` : ``,
    r.summary ? `--- Summary ---\n${r.summary}\n` : ``,
    r.otaState ? `--- OTA State ---\n${r.otaState}\n` : ``,
    r.addonsState ? `--- Add-ons State ---\n${r.addonsState}\n` : ``,
    r.crash ? `--- Crash Buffer ---\n${r.crash}\n` : ``,
    r.logcat ? `--- Logcat ---\n${r.logcat}\n` : ``,
    r.dmesg ? `--- Kernel dmesg ---\n${r.dmesg}\n` : ``,
  ]
    .filter(Boolean)
    .join("\n");
}
