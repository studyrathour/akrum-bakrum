"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";

interface ReportDetail {
  id: string;
  receivedAt: string;
  source: string;
  severity: "info" | "warn" | "error" | "critical";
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

type SectionKey = "summary" | "otaState" | "addonsState" | "crash" | "logcat" | "dmesg";

const LABELS: Record<SectionKey, string> = {
  summary: "Summary",
  otaState: "OTA State",
  addonsState: "Add-ons",
  crash: "Crash Buffer",
  logcat: "Logcat",
  dmesg: "Kernel dmesg",
};

export default function LogDetailPage() {
  const params = useParams<{ id: string }>();
  const id = params?.id;
  const [report, setReport] = useState<ReportDetail | null>(null);
  const [tab, setTab] = useState<SectionKey>("summary");
  const [err, setErr] = useState("");

  useEffect(() => {
    if (!id) return;
    fetch(`/api/logs/${id}`, { cache: "no-store" })
      .then((r) => r.json())
      .then((d) => {
        if (!d.ok) throw new Error(d.error || "Not found");
        setReport(d.report);
      })
      .catch((e) => setErr(e instanceof Error ? e.message : "Failed to load"));
  }, [id]);

  if (err) {
    return (
      <main className="wrap">
        <Link href="/">← Back to dashboard</Link>
        <div className="card" style={{ marginTop: 16, color: "var(--err)" }}>{err}</div>
      </main>
    );
  }

  if (!report) {
    return <main className="wrap" style={{ color: "var(--dim)" }}>Loading report…</main>;
  }

  return (
    <main className="wrap">
      <div className="header">
        <div>
          <Link href="/" style={{ fontSize: 13 }}>← Back to all reports</Link>
          <h1 style={{ margin: "8px 0 4px", fontSize: 24 }}>{report.title}</h1>
          <div className="meta">
            <span className={`pill ${report.severity}`}>{report.severity}</span>
            <span className="pill ok">{report.source}</span>
            <span>{report.id}</span>
            <span>· {report.osVersion}{report.versionCode ? ` (v${report.versionCode})` : ""}</span>
            <span>· Mode: {report.osMode}</span>
            <span>· {new Date(report.receivedAt).toLocaleString()}</span>
          </div>
        </div>
        <a className="btn" href={`/api/logs/${report.id}?format=txt`}>Download .txt</a>
      </div>

      {report.message && (
        <div className="card">
          <div style={{ fontSize: 12, color: "var(--dim)", marginBottom: 4 }}>Message</div>
          <div style={{ whiteSpace: "pre-wrap" }}>{report.message}</div>
        </div>
      )}

      <div className="card">
        <div className="tabs">
          {(Object.keys(LABELS) as SectionKey[]).map((k) => (
            <button
              key={k}
              className={`tab ${tab === k ? "active" : ""}`}
              onClick={() => setTab(k)}
            >
              {LABELS[k]}
            </button>
          ))}
        </div>
        <pre className="logbox">{report[tab] || `(No ${LABELS[tab]} data captured in this report.)`}</pre>
      </div>
    </main>
  );
}
