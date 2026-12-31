import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

// Only public, read-only backend endpoints are reachable through this proxy.
const allowed = new Set(["api/v1/zones", "api/v1/roads/network"]);

export async function GET(_request: Request, context: { params: Promise<{ path: string[] }> }) {
  if (process.env.NEXT_PUBLIC_READ_ONLY_PREVIEW !== "true") return new NextResponse(null, { status: 404 });
  const path = (await context.params).path.join("/");
  if (!allowed.has(path)) return new NextResponse(null, { status: 404 });
  try {
    const origin = new URL(process.env.NER_PREVIEW_API_ORIGIN || "");
    if (origin.protocol !== "https:" || origin.username || origin.password ||
      origin.pathname !== "/" || origin.search || origin.hash) throw Error("Invalid origin");
    const response = await fetch(origin.origin + "/" + path, {
      cache: "no-store", redirect: "error", signal: AbortSignal.timeout(25000),
      headers: { Accept: "application/json" },
    });
    if (!response.ok || !response.headers.get("content-type")?.includes("application/json"))
      throw Error("Upstream unavailable");
    return new NextResponse(await response.text(), {
      headers: { "Content-Type": "application/json", "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff" },
    });
  } catch {
    return NextResponse.json({ error: "Public preview data unavailable" }, { status: 503 });
  }
}
