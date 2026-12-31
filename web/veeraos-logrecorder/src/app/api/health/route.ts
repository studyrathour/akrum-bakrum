import { NextResponse } from "next/server";
import { listReports } from "@/lib/store";

export const dynamic = "force-dynamic";

export async function GET() {
  const items = listReports();
  return NextResponse.json({
    ok: true,
    service: "veeraos-logrecorder",
    reportsCount: items.length,
    timestamp: new Date().toISOString(),
  });
}
