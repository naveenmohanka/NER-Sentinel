"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiBase, apiHeaders, type FieldReport, type ReviewStatus } from "@/lib/sentinel-api";
import ReviewPanel from "./ReviewPanel";

const states = {
  PENDING: { label: "Pending", style: "bg-amber-100 text-amber-950" },
  VERIFIED: { label: "Verified", style: "bg-teal-100 text-teal-950" },
  REJECTED: { label: "Rejected", style: "bg-slate-200 text-slate-800" }
};

type Props = { locate: (report: FieldReport | null) => void };

export default function ActiveIncidentsLog({ locate }: Props) {
  const [reports, setReports] = useState<FieldReport[]>([]);
  const [status, setStatus] = useState("Loading reports…");
  const [filter, setFilter] = useState<ReviewStatus>("PENDING");
  const [selected, select] = useState<string | null>(null);
  const [notice, setNotice] = useState("");
  const [attempt, retry] = useState(0);

  useEffect(() => {
    let disposed = false;
    let timer: ReturnType<typeof setTimeout>;
    const controller = new AbortController();
    async function poll() {
      try {
        const response = await fetch(apiBase + "/api/v1/reports", {
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(12000)]),
          cache: "no-store", headers: apiHeaders()
        });
        if (response.status === 401 || response.status === 403) throw Error("access");
        if (!response.ok) throw Error();
        const data: FieldReport[] = await response.json();
        if (!Array.isArray(data) || data.some(r => !Object.hasOwn(states, r.review_status)
            || !Number.isInteger(r.review_version))) throw Error();
        if (disposed) return;
        setReports(data);
        setStatus("Updated " + new Date().toLocaleTimeString());
      } catch (e) {
        if (disposed) return;
        setReports([]);
        select(null);
        locate(null);
        setStatus(e instanceof Error && e.message === "access"
          ? "Access denied. Check your token in Settings." : "Report queue unavailable.");
      } finally {
        if (!disposed) timer = setTimeout(poll, 15000);
      }
    }
    void poll();
    return () => { disposed = true; controller.abort(); clearTimeout(timer); };
  }, [attempt, locate]);

  const shown = reports.filter(r => r.review_status === filter);
  function changeFilter(next: ReviewStatus) {
    setFilter(next); select(null); setNotice(""); locate(null);
  }
  function refresh() { retry(n => n + 1); }
  function saved(next: ReviewStatus) {
    changeFilter(next);
    setNotice("Decision saved · " + states[next].label);
    refresh();
  }

  return <section id="reports" className="rounded-2xl bg-white p-4 shadow-sm space-y-4 md:p-6">
    <div className="flex flex-wrap items-center justify-between gap-2">
      <div>
        <h2 className="text-xl font-bold">Field report review</h2>
        <p role="status" className="text-sm text-slate-600">{status}</p>
      </div>
      <div className="flex gap-4 text-sm font-semibold text-teal-800">
        <Link className="underline" href="/settings">Settings</Link>
        <button type="button" onClick={refresh} className="underline">Refresh</button>
      </div>
    </div>
    <div className="flex flex-wrap gap-2">
      {(Object.keys(states) as ReviewStatus[]).map(key =>
        <button type="button" key={key} aria-pressed={filter === key} onClick={() => changeFilter(key)}
          className={"rounded-lg px-3 py-2 text-sm font-semibold " +
            (filter === key ? "bg-slate-900 text-white" : "bg-slate-100 text-slate-700")}>
          {states[key].label} · {reports.filter(r => r.review_status === key).length}
        </button>)}
    </div>
    {notice && <p role="status" className="font-semibold text-teal-800">{notice}</p>}
    {selected && !shown.some(r => r.report_id === selected) &&
      <p role="status">The selected report changed. Check the other review queues.</p>}
    {status.startsWith("Updated") && !shown.length && <p>No {states[filter].label.toLowerCase()} reports.</p>}
    <ul className="space-y-3">
      {shown.map(r => <li key={r.report_id} className="rounded-xl border border-slate-200 p-4 wrap-anywhere">
        <div className="flex flex-wrap items-center gap-2">
          <strong>{r.report_type}</strong>
          <span className={"rounded px-2 py-1 text-xs font-semibold " + states[filter].style}>{states[filter].label}</span>
        </div>
        <p className="my-1 text-sm">{r.zone_id || "Outside sample zones"} · {r.lat}, {r.lng}
          {" · "}{new Date(r.timestamp).toLocaleString()}</p>
        <p className="text-xs text-slate-600">Report {r.report_id} · Revision {r.review_version}</p>
        <div className="mt-3 flex flex-wrap gap-4 text-sm font-bold text-teal-800">
          <button type="button" aria-expanded={selected === r.report_id} onClick={() => {
            select(selected === r.report_id ? null : r.report_id); setNotice("");
          }}>{selected === r.report_id ? "Close review" : "Review report"}</button>
          <button type="button" onClick={() => { locate({ ...r }); document.getElementById("zone-map")?.scrollIntoView(); }}>
            Locate on map
          </button>
        </div>
        {selected === r.report_id && <ReviewPanel key={r.review_version} report={r} refresh={refresh} saved={saved} />}
      </li>)}
    </ul>
  </section>;
}
