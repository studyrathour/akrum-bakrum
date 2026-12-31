import { NextRequest, NextResponse } from "next/server";
import { deleteReport, formatReportText, getReport } from "@/lib/store";

export const dynamic = "force-dynamic";

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const { id } = await context.params;
  const report = getReport(id);
  if (!report) {
    return NextResponse.json({ ok: false, error: "Report not found" }, { status: 404 });
  }
  const { searchParams } = new URL(req.url);
  if (searchParams.get("format") === "txt") {
    return new NextResponse(formatReportText(report), {
      status: 200,
      headers: {
        "Content-Type": "text/plain; charset=utf-8",
        "Content-Disposition": `attachment; filename="${report.id}.txt"`,
      },
    });
  }
  return NextResponse.json({ ok: true, report });
}

export async function DELETE(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const requiredKey = process.env.LOG_API_KEY;
  if (requiredKey) {
    const auth = req.headers.get("authorization") || "";
    const headerKey = req.headers.get("x-veeraos-key") || "";
    if (auth !== `Bearer ${requiredKey}` && headerKey !== requiredKey) {
      return NextResponse.json({ ok: false, error: "Unauthorized" }, { status: 401 });
    }
  }
  const { id } = await context.params;
  const ok = deleteReport(id);
  if (!ok) {
    return NextResponse.json({ ok: false, error: "Report not found" }, { status: 404 });
  }
  return NextResponse.json({ ok: true, deleted: id });
}
