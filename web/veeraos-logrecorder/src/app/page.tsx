"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";

interface ReportSummary {
  id: string;
  receivedAt: string;
  source: string;
  severity: "info" | "warn" | "error" | "critical";
  osVersion: string;
  versionCode: number;
  buildDisplay: string;
  osMode: string;
  deviceModel: string;
  title: string;
  hasCrash: boolean;
  hasLogcat: boolean;
  hasDmesg: boolean;
}

export default function HomePage() {
  const [reports, setReports] = useState<ReportSummary[]>([]);
  const [q, setQ] = useState("");
  const [severity, setSeverity] = useState("all");
  const [source, setSource] = useState("all");
  const [loading, setLoading] = useState(true);
  const [err, setErr] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setErr("");
    try {
      const params = new URLSearchParams();
      if (q.trim()) params.set("q", q.trim());
      if (severity !== "all") params.set("severity", severity);
      if (source !== "all") params.set("source", source);
      const res = await fetch(`/api/logs?${params.toString()}`, { cache: "no-store" });
      const data = await res.json();
      if (!data.ok) throw new Error(data.error || "Failed to load reports");
      setReports(data.reports || []);
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Failed to fetch logs");
    } finally {
      setLoading(false);
    }
  }, [q, severity, source]);

  useEffect(() => {
    load();
  }, [load]);

  const sendTestLog = async () => {
    await fetch("/api/logs", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        source: "ota",
        severity: "info",
        osVersion: "VeeraOS v9 (Android 18 Beta 2)",
        versionCode: 9,
        osMode: "custom",
        title: "Sample OTA check ping",
        message: "Verified log recorder ingestion endpoint.",
        otaState: "CURRENT_VERSION_CODE=9\nREMOTE_STATUS=UP_TO_DATE",
      }),
    });
    load();
  };

  return (
    <main className="wrap">
      <div className="header">
        <div className="brand">
          <div>
            <h1 style={{ margin: 0, fontSize: 26, letterSpacing: -0.3 }}>VeeraOS Log Recorder</h1>
            <div style={{ color: "var(--dim)", fontSize: 13, marginTop: 3 }}>
              Live diagnostic reports, OTA checks, add-on installs & user feedback
            </div>
          </div>
          <span className="badge">Android 18 Beta 2</span>
        </div>
        <div style={{ display: "flex", gap: 8 }}>
          <button className="btn ghost" onClick={sendTestLog}>Send Test Log</button>
          <button className="btn" onClick={load}>Refresh</button>
        </div>
      </div>

      <section className="card">
        <div className="controls">
          <input
            type="text"
            placeholder="Search report ID, title, build, crash..."
            value={q}
            onChange={(e) => setQ(e.target.value)}
          />
          <select value={severity} onChange={(e) => setSeverity(e.target.value)}>
            <option value="all">All severities</option>
            <option value="info">Info</option>
            <option value="warn">Warning</option>
            <option value="error">Error</option>
            <option value="critical">Critical</option>
          </select>
          <select value={source} onChange={(e) => setSource(e.target.value)}>
            <option value="all">All sources</option>
            <option value="report">System Report</option>
            <option value="feedback">Feedback</option>
            <option value="ota">OTA Update</option>
            <option value="addon">Add-ons</option>
            <option value="installer">Installer</option>
          </select>
        </div>
      </section>

      {err && <div className="card" style={{ borderColor: "var(--err)", color: "var(--err)" }}>{err}</div>}

      <div style={{ color: "var(--dim)", fontSize: 13, marginBottom: 10 }}>
        {loading ? "Loading reports..." : `${reports.length} report${reports.length === 1 ? "" : "s"}`}
      </div>

      {!loading && reports.length === 0 ? (
        <div className="card">
          <div style={{ fontWeight: 600, marginBottom: 6 }}>No reports received yet</div>
          <div style={{ color: "var(--dim)", fontSize: 13, marginBottom: 10 }}>
            Push logs from VeeraOS using <code>a18pc-installer report-push</code> or POST JSON directly to <code>/api/logs</code>:
          </div>
          <pre className="logbox" style={{ margin: 0 }}>{`curl -X POST https://<your-app>.vercel.app/api/logs \\
  -H "Content-Type: application/json" \\
  -d '{"source":"report","severity":"info","title":"VeeraOS Boot OK","osVersion":"VeeraOS v9","versionCode":9}'`}</pre>
        </div>
      ) : (
        <div className="list">
          {reports.map((r) => (
            <Link key={r.id} href={`/logs/${r.id}`} className="row" style={{ color: "inherit" }}>
              <div>
                <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
                  <span className={`pill ${r.severity}`}>{r.severity}</span>
                  <span className="pill ok">{r.source}</span>
                  <strong style={{ fontSize: 15 }}>{r.title}</strong>
                </div>
                <div className="meta">
                  <span>{r.id}</span>
                  <span>·</span>
                  <span>{r.osVersion}{r.versionCode ? ` (v${r.versionCode})` : ""}</span>
                  <span>·</span>
                  <span>Mode: {r.osMode}</span>
                  {r.hasCrash && <span style={{ color: "var(--err)" }}>· crash buffer</span>}
                  {r.hasLogcat && <span>· logcat</span>}
                  {r.hasDmesg && <span>· dmesg</span>}
                </div>
              </div>
              <div style={{ fontSize: 12, color: "var(--dim)", whiteSpace: "nowrap" }}>
                {new Date(r.receivedAt).toLocaleString()}
              </div>
            </Link>
          ))}
        </div>
      )}
    </main>
  );
}
