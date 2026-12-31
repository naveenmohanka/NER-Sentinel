"use client";

import { useEffect, useState } from "react";
import { targetHref, useFragmentTarget } from "@/lib/fragment-target";
import Link from "next/link";
import { apiBase, apiHeaders } from "@/lib/sentinel-api";
import { useAlerts, timeLabel, type PilotAlert } from "@/lib/command-feed";
import { EmptyState, FeedIndicator, FeedProblem, Metric, PageHeading, StatusPill } from "@/components/CommandUI";
import { Icon } from "@/components/Sidebar";

type Event = { revision: number; status: string; actor: string; reason: string; event_at: number };
const filters = ["ALL", "PENDING", "APPROVED", "CANCELLED", "EXPIRED"] as const;

function AlertActions({ alert, refresh, result }: { alert: PilotAlert; refresh: () => void; result: (s: string) => void }) {
  const [history, setHistory] = useState<Event[] | null>(null);
  const [historyError, failHistory] = useState(false);
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [attempt, reload] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    void fetch(apiBase + "/api/v1/alerts/" + encodeURIComponent(alert.id) + "/history", {
      headers: apiHeaders(), cache: "no-store", signal: AbortSignal.any([controller.signal, AbortSignal.timeout(12000)])
    }).then(async response => {
      if (!response.ok) throw Error();
      const events: unknown = await response.json();
      if (!Array.isArray(events)) throw Error();
      if (!controller.signal.aborted) setHistory(events);
    }).catch(() => { if (!controller.signal.aborted) failHistory(true); });
    return () => controller.abort();
  }, [alert.id, alert.version, attempt]);

  async function act(action: "APPROVE" | "CANCEL") {
    if (!reason.trim() || busy || history == null || historyError) return;
    setBusy(true);
    try {
      const response = await fetch(apiBase + "/api/v1/alerts/" + encodeURIComponent(alert.id) + "/actions", {
        method: "POST", headers: { ...apiHeaders(), "Content-Type": "application/json" },
        signal: AbortSignal.timeout(12000),
        body: JSON.stringify({ action, reason: reason.trim(), version: alert.version })
      });
      if (!response.ok) throw Error(response.status === 409
        ? "The alert changed or expired. Review its latest history."
        : "Action was not confirmed. Check access and refresh before retrying.");
      result(action === "APPROVE" ? "Approved for the app inbox." : "Alert cancelled.");
      setReason(""); setHistory(null); reload(n => n + 1);
    } catch (error) {
      result(error instanceof Error ? error.message : "Check the alert history before retrying.");
      setHistory(null); reload(n => n + 1);
    } finally { setBusy(false); refresh(); }
  }

  return <div className="panel-rule p-4 space-y-4">
    <div><h3 className="font-bold text-sm">Review history</h3>
      {historyError ? <div className="mt-2 text-sm text-red-800">History unavailable. <button className="text-link"
        onClick={() => { setHistory(null); failHistory(false); reload(n => n + 1); }}>Retry</button></div>
        : history == null ? <p className="mt-2 text-sm text-slate-600" role="status">Loading review history…</p>
        : !history.length ? <p className="mt-2 text-sm text-slate-600">No decisions recorded.</p>
        : <ol className="mt-2 space-y-2">{history.map(event => <li key={event.revision} className="rounded-lg bg-slate-50 p-3 text-sm">
          <div className="flex flex-wrap gap-2 items-center"><StatusPill status={event.status} /><span className="text-xs text-slate-600">{timeLabel(event.event_at)}</span></div>
          <p className="mt-2 wrap-anywhere">{event.reason}</p><p className="text-xs text-slate-600 mt-1">Reviewer · {event.actor}</p>
        </li>)}</ol>}
    </div>
    {["PENDING", "APPROVED"].includes(alert.status) && <div className="space-y-3">
      <label className="field-label">Decision reason
        <textarea rows={3} className="form-control" maxLength={500} placeholder="Record the verification checks or reason for cancellation."
          value={reason} disabled={busy} onChange={e => setReason(e.target.value)} />
      </label>
      <p className="text-xs text-slate-600">Approval publishes a pilot notice in the app and can queue background delivery if enabled on the server.</p>
      <div className="flex flex-wrap gap-2">
        {alert.status === "PENDING" && <button className="btn btn-primary" disabled={!reason.trim() || busy || history == null || historyError}
          onClick={() => void act("APPROVE")}><Icon name="check_circle" /> Approve in-app notice</button>}
        <button className="btn" disabled={!reason.trim() || busy || history == null || historyError}
          onClick={() => void act("CANCEL")}><Icon name="cancel" /> Cancel alert</button>
      </div>
    </div>}
  </div>;
}

export default function AlertsPage() {
  const feed = useAlerts();
  const [filter, setFilter] = useState<typeof filters[number]>("ALL");
  const [selected, select] = useState<string | null>(null);
  const [language, setLanguage] = useState("en");
  const [notice, setNotice] = useState("");
  const target = useFragmentTarget("alert");
  const [dismissedTarget, dismissTarget] = useState<string | null>(null);
  const activeTarget = target !== dismissedTarget ? target : null;
  const activeFilter = activeTarget ? "ALL" : filter;
  const activeSelection = activeTarget ?? selected;
  const targetFound = !!activeTarget && feed.data.some(a => a.id === activeTarget);
  useEffect(() => {
    if (!activeTarget || !targetFound || feed.status !== "ready") return;
    const frame = requestAnimationFrame(() => {
      const row = document.getElementById("alert-" + activeTarget);
      row?.focus({ preventScroll: true });
      row?.scrollIntoView({ block: "start" });
    });
    return () => cancelAnimationFrame(frame);
  }, [activeTarget, targetFound, feed.status]);
  function clearTarget() {
    if (activeTarget) dismissTarget(activeTarget);
  }
  const visible = feed.data.filter(a => activeFilter === "ALL" || a.status === activeFilter)
    .sort((a, b) => Number(b.status === "PENDING") - Number(a.status === "PENDING") || b.createdAt - a.createdAt);
  const count = (status?: string) => feed.status === "ready" ? feed.data.filter(a => !status || a.status === status).length : "—";

  return <>
    <PageHeading eyebrow="Operations · Alert management" title="Officer alert review" description="Review candidates from verified pilot-zone reports. Publication is an explicit officer decision.">
      <Link href="/#reports" className="btn"><Icon name="fact_check" /> Field reports</Link>
      <button className="btn" type="button" onClick={feed.refresh}><Icon name="refresh" /> Refresh</button>
    </PageHeading>
    <div className="metric-grid">
      <Metric label="Alert records" value={count()} icon="notifications" detail="Connected alert queue" tone="blue" />
      <Metric label="Pending" value={count("PENDING")} icon="pending_actions" detail="Not published" tone="amber" />
      <Metric label="Approved" value={count("APPROVED")} icon="campaign" detail="Approved in-app notices" />
      <Metric label="Cancelled" value={count("CANCELLED")} icon="cancel" detail="Cancelled notices" tone="slate" />
    </div>
    {feed.status === "ready" && feed.data.some(a => a.status === "PENDING") && <section className="pending-callout">
      <span className="pending-callout-icon"><Icon name="notifications_active" /></span>
      <div><strong>Pending notices need review</strong><p>Check the source report before deciding whether to publish.</p></div>
      <button className="btn btn-primary" type="button" onClick={() => {
        clearTarget(); setFilter("PENDING"); select(null); setNotice("");
        document.getElementById("alert-queue")?.scrollIntoView({ block: "start" });
      }}>Review pending <Icon name="arrow_forward" /></button>
    </section>}
    <div className="notice alert-guidance mb-5"><Icon name="info" /> <span>Check the source report before approval. A pilot notice is not a validated emergency warning or a dispatch order.</span></div>
    <section className="panel" id="alert-queue">
      <div className="panel-header"><div><h2>Alert queue</h2><p>Messages and decision history</p></div>
        <FeedIndicator status={feed.status} updated={feed.updated} /></div>
      <div className="px-4 pb-4 flex flex-wrap items-center justify-between gap-3">
        <div className="filter-tabs" aria-label="Alert status">
          {filters.map(status => <button type="button" key={status} aria-pressed={activeFilter === status}
            onClick={() => { clearTarget(); setFilter(status); select(null); }}>
            {status === "ALL" ? "All" : status.charAt(0) + status.slice(1).toLowerCase()} · {count(status === "ALL" ? undefined : status)}
          </button>)}
        </div>
        <label className="flex items-center gap-2 text-sm font-semibold text-slate-600">Language
          <select className="form-control !w-auto" value={language} onChange={e => setLanguage(e.target.value)}>
            <option value="en">English</option><option value="hi">Hindi</option><option value="ne">Nepali</option>
          </select>
        </label>
      </div>
      {activeTarget && feed.status === "ready" && !targetFound && <p className="notice mx-4 mb-3" role="status">
        The linked alert is unavailable in the current alert queue.
      </p>}
      {notice && <p role="status" className="mx-4 mb-3 notice">{notice}</p>}
      {feed.status !== "ready" ? <div className="panel-body panel-rule"><FeedProblem status={feed.status} subject="alert queue" retry={feed.refresh} /></div>
        : !visible.length ? <div className="panel-body panel-rule"><EmptyState icon="notifications_none" title="No matching alerts" detail="No alerts returned for this filter." /></div>
        : <div className="panel-rule p-4 space-y-3">
          {visible.map(a => <article key={a.id} id={"alert-" + a.id} tabIndex={-1} className={"alert-record " + (a.status === "PENDING" ? "needs-review" : "")}>
            <div className="p-4">
              <div className="flex flex-wrap gap-2 items-center">
                <span className="report-icon"><Icon name="notifications_active" /></span>
                <div className="flex-1 min-w-0"><div className="flex items-center gap-2 flex-wrap">
                  <h3 className="alert-record-title">{a.zone}</h3><StatusPill status={a.status} /></div>
                  <p className="text-xs text-slate-600 mt-1">Acknowledged · {a.acknowledgements} · Created {timeLabel(a.createdAt)}</p></div>
              </div>
              <p className="alert-message">{a.messages[language] || a.messages.en}</p>
              <p className="mt-2 text-xs text-slate-600 wrap-anywhere">Expires {timeLabel(a.expiresAt)} · Source report {a.reportId}</p>
              <div className="mt-3 flex flex-wrap gap-2">
                <a className="btn" href={targetHref("/live-situation", "report", a.reportId)}><Icon name="fact_check" /> Source report</a>
                <button type="button" className="btn btn-primary" aria-expanded={activeSelection === a.id}
                  onClick={() => { clearTarget(); select(activeSelection === a.id ? null : a.id); setNotice(""); }}>
                  {activeSelection === a.id ? "Close review" : "Review history and actions"}
                </button>
              </div>
            </div>
            {activeSelection === a.id && <AlertActions key={a.id + ":" + a.version} alert={a} refresh={feed.refresh} result={setNotice} />}
          </article>)}
        </div>}
    </section>
  </>;
}
