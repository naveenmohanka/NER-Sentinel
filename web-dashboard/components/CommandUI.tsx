import type { ReactNode } from "react";
import Link from "next/link";
import { Icon } from "./Sidebar";
import type { FeedStatus } from "@/lib/command-feed";

export function PageHeading({ title, description, eyebrow, children }: { title: string; description: string; eyebrow?: string; children?: ReactNode }) {
  return <div className="page-heading"><div>{eyebrow && <p className="eyebrow">{eyebrow}</p>}<h1>{title}</h1><p>{description}</p></div>
    {children && <div className="heading-actions">{children}</div>}</div>;
}
export function FeedIndicator({ status, updated }: { status: FeedStatus; updated: Date | null }) {
  return <span className={"feed-status " + status} role="status"><span className="dot" />
    {status === "ready" ? "Updated " + (updated?.toLocaleTimeString("en-IN", {
      timeZone: "Asia/Kolkata", hour: "2-digit", minute: "2-digit", hour12: false
    }) ?? "") + " IST" : status === "loading" ? "Connecting…" : status === "denied" ? "Access required" : "Unavailable"}
  </span>;
}
export function Metric({ label, value, icon, detail, tone = "" }: {
  label: string; value: number | string; icon: string; detail: string; tone?: string;
}) {
  return <div className="metric-card">
    <div className="metric-title"><span>{label}</span><span className={"metric-icon " + tone}><Icon name={icon} /></span></div>
    <span className="metric-value">{value}</span><p className="metric-detail">{detail}</p>
  </div>;
}
export function EmptyState({ icon = "inbox", title, detail, children }: {
  icon?: string; title: string; detail?: string; children?: ReactNode;
}) {
  return <div className="state-box"><Icon name={icon} /><strong>{title}</strong>{detail && <p>{detail}</p>}
    {children && <div className="mt-3">{children}</div>}</div>;
}
export function FeedProblem({ status, subject, retry }: { status: FeedStatus; subject: string; retry: () => void }) {
  if (status === "loading") return <EmptyState icon="hourglass_top" title={"Loading " + subject + "…"} />;
  if (status === "denied") return <EmptyState icon="lock" title="Permission required" detail={"Your session cannot read " + subject + "."}>
    <Link className="btn" href="/settings">Connection settings</Link>
  </EmptyState>;
  return <EmptyState icon="cloud_off" title={subject.charAt(0).toUpperCase() + subject.slice(1) + " unavailable"}
    detail="No current data can be confirmed. Check the API connection.">
    <button type="button" className="btn" onClick={retry}><Icon name="refresh" /> Retry</button>
  </EmptyState>;
}
export function StatusPill({ status }: { status: string }) {
  return <span className={"status-pill status-" + status.toLowerCase()}>
    {status.charAt(0) + status.slice(1).toLowerCase().replaceAll("_", " ")}
  </span>;
}
export function RouteCard({ href, icon, title, detail }: { href: string; icon: string; title: string; detail: string }) {
  return <Link className="route-card" href={href}><span className="report-icon"><Icon name={icon} /></span>
    <span><strong>{title}</strong><small>{detail}</small></span><Icon name="chevron_right" className="end" />
  </Link>;
}
