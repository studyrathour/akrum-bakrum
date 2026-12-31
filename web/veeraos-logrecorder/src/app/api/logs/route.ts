import { NextRequest, NextResponse } from "next/server";
import { createReport, listReports } from "@/lib/store";

export const dynamic = "force-dynamic";

function isAuthorized(req: NextRequest): boolean {
  const requiredKey = process.env.LOG_API_KEY;
  if (!requiredKey) return true;
  const auth = req.headers.get("authorization") || "";
  const headerKey = req.headers.get("x-veeraos-key") || "";
  return auth === `Bearer ${requiredKey}` || headerKey === requiredKey;
}

export async function GET(req: NextRequest) {
  const { searchParams } = new URL(req.url);
  const items = listReports({
    severity: searchParams.get("severity"),
    source: searchParams.get("source"),
    q: searchParams.get("q"),
  });
  return NextResponse.json({
    ok: true,
    count: items.length,
    reports: items.map((r) => ({
      id: r.id,
      receivedAt: r.receivedAt,
      source: r.source,
      severity: r.severity,
      osVersion: r.osVersion,
      versionCode: r.versionCode,
      buildDisplay: r.buildDisplay,
      osMode: r.osMode,
      deviceModel: r.deviceModel,
      title: r.title,
      hasCrash: Boolean(r.crash.trim()),
      hasLogcat: Boolean(r.logcat.trim()),
      hasDmesg: Boolean(r.dmesg.trim()),
    })),
  });
}

export async function POST(req: NextRequest) {
  if (!isAuthorized(req)) {
    return NextResponse.json({ ok: false, error: "Unauthorized" }, { status: 401 });
  }
  try {
    const contentType = req.headers.get("content-type") || "";
    let payload: Record<string, unknown>;
    if (contentType.includes("application/json")) {
      payload = (await req.json()) as Record<string, unknown>;
    } else {
      const text = await req.text();
      payload = {
        source: "raw",
        title: "Raw VeeraOS Log Upload",
        summary: text,
      };
    }
    const created = createReport(payload);
    const origin = req.headers.get("x-forwarded-proto")
      ? `${req.headers.get("x-forwarded-proto")}://${req.headers.get("host")}`
      : new URL(req.url).origin;
    return NextResponse.json(
      {
        ok: true,
        id: created.id,
        receivedAt: created.receivedAt,
        url: `${origin}/logs/${created.id}`,
        rawUrl: `${origin}/api/logs/${created.id}?format=txt`,
      },
      { status: 201 }
    );
  } catch (err) {
    return NextResponse.json(
      { ok: false, error: err instanceof Error ? err.message : "Invalid payload" },
      { status: 400 }
    );
  }
}
