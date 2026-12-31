"use client";

import { useEffect, useState } from "react";
import { useFragmentTarget } from "@/lib/fragment-target";
import { type Feed, reportLabel, reportIcon, timeLabel, reportCount } from "@/lib/command-feed";
import type { FieldReport, ReviewStatus } from "@/lib/sentinel-api";
import { FeedIndicator, FeedProblem, EmptyState, StatusPill } from "./CommandUI";
import { Icon } from "./Sidebar";
import ReviewPanel from "./ReviewPanel";

const filters = ["ALL", "PENDING", "VERIFIED", "REJECTED"] as const;
type Filter = typeof filters[number];
const labels = { ALL: "All reports", PENDING: "Pending", VERIFIED: "Verified", REJECTED: "Rejected" };

type Props = { feed: Feed<FieldReport>; locate: (id: string) => void; locatedId?: string; initialFilter?: Filter };

export default function ActiveIncidentsLog({ feed, locate, locatedId, initialFilter = "PENDING" }: Props) {
  const [filter, setFilter] = useState<Filter>(initialFilter);
  const [query, search] = useState("");
  const [selected, select] = useState<string | null>(null);
  const [notice, setNotice] = useState("");
  const target = useFragmentTarget("report");
  const [dismissedTarget, dismissTarget] = useState<string | null>(null);
  const activeTarget = target !== dismissedTarget ? target : null;
  const activeFilter = activeTarget ? "ALL" : filter;
  const activeSelection = activeTarget ?? selected;
  const targetFound = !!activeTarget && feed.data.some(r => r.report_id === activeTarget);
  useEffect(() => {
    if (!activeTarget || !targetFound || feed.status !== "ready") return;
    const frame = requestAnimationFrame(() => {
      const row = document.getElementById("report-" + activeTarget);
      row?.focus({ preventScroll: true });
      row?.scrollIntoView({ block: "start" });
    });
    return () => cancelAnimationFrame(frame);
  }, [activeTarget, targetFound, feed.status]);
  function selectReport(id: string) {
    if (activeTarget) dismissTarget(activeTarget);
    select(activeSelection === id ? null : id);
    setNotice("");
  }
  const needle = query.trim().toLowerCase();
  const shown = feed.data.filter(r => (activeFilter === "ALL" || r.review_status === activeFilter) &&
    (!needle || [reportLabel(r.report_type), r.report_type, r.zone_id ?? "outside sample zones", r.report_id]
      .some(text => text.toLowerCase().includes(needle))));

  function changeFilter(next: Filter) {
    if (activeTarget) dismissTarget(activeTarget);
    setFilter(next); select(null); setNotice("");
  }
  function saved(next: ReviewStatus) {
    changeFilter(next);
    setNotice("Decision saved · " + labels[next]);
    feed.refresh();
  }

  return <section id="reports" className="panel">
    <div className="panel-header">
      <div><h2>Field report review</h2><p>Reports submitted to the configured backend</p></div>
      <div className="flex items-center flex-wrap gap-2">
        <FeedIndicator status={feed.status} updated={feed.updated} />
        <button type="button" className="btn" onClick={feed.refresh}><Icon name="refresh" /> Refresh</button>
      </div>
    </div>
    <div className="px-4 pb-4 flex flex-wrap justify-between gap-3">
      <div className="filter-tabs" aria-label="Review status">
        {filters.map(key => <button type="button" key={key} aria-pressed={activeFilter === key}
          onClick={() => changeFilter(key)}>{labels[key]} · {reportCount(feed, key === "ALL" ? undefined : key)}</button>)}
      </div>
      <label className="flex items-center min-w-0 gap-2 rounded-lg border border-slate-200 px-3 text-slate-600">
        <Icon name="search" className="!text-[18px]" />
        <input aria-label="Search reports" value={query} onChange={e => search(e.target.value)}
          placeholder="Type, zone or report ID" className="w-44 min-w-0 py-2 text-sm outline-none text-slate-800" />
      </label>
    </div>
    {activeTarget && feed.status === "ready" && !targetFound && <p className="notice mx-4 mb-3" role="status">
      The linked report is unavailable in the current report feed.
    </p>}
    {notice && <p role="status" className="mx-4 mb-3 rounded-lg bg-teal-50 p-3 text-sm font-semibold text-teal-900">{notice}</p>}
    {feed.status !== "ready" ? <div className="panel-body panel-rule"><FeedProblem status={feed.status} subject="field reports" retry={feed.refresh} /></div>
      : !shown.length ? <div className="panel-body panel-rule"><EmptyState icon="fact_check"
        title={needle ? "No matching reports" : "No " + (filter === "ALL" ? "" : labels[filter].toLowerCase() + " ") + "reports"}
        detail={needle ? "Search another incident type, zone or report ID." : "The connected report queue is empty for this filter."}>
        {needle && <button className="btn" type="button" onClick={() => search("")}>Clear search</button>}
      </EmptyState></div>
      : <ul className="border-t border-slate-200">
        {shown.map(r => <li key={r.report_id} id={"report-" + r.report_id} tabIndex={-1} className={"report-row " + (activeSelection === r.report_id ? "expanded" : "")}>
          <div className="flex items-start gap-3">
            <span className="report-icon"><Icon name={reportIcon(r.report_type)} /></span>
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center gap-2">
                <strong className="report-title">{reportLabel(r.report_type)}</strong><StatusPill status={r.review_status} />
                {locatedId === r.report_id && <span className="text-xs font-semibold text-teal-700">Selected on map</span>}
              </div>
              <p className="report-meta mt-1">{r.zone_id || "Outside sample zones"} · {timeLabel(r.timestamp)}</p>
              <p className="report-meta mt-1 flex items-center flex-wrap gap-2">
                <span>{r.lat.toFixed(5)}, {r.lng.toFixed(5)}</span><span aria-hidden="true">·</span>
                <Icon name={r.image_url ? "photo_camera" : "image_not_supported"} className="!text-[15px]" />
                {r.image_url ? "Photo attached" : "No photo"}
              </p>
              <p className="mt-1 text-[11px] text-slate-500 wrap-anywhere">Report {r.report_id} · Rev {r.review_version}</p>
            </div>
            <div className="hidden md:flex flex-wrap items-center gap-2">
              <button type="button" className="btn" onClick={() => locate(r.report_id)}><Icon name="my_location" /> Locate on map</button>
              <button type="button" aria-expanded={activeSelection === r.report_id}
                className={"btn " + (r.review_status === "PENDING" ? "btn-primary" : "")} onClick={() => selectReport(r.report_id)}>{activeSelection === r.report_id ? "Close review" : "Review report"}<Icon name="chevron_right" /></button>
            </div>
          </div>
          <div className="flex md:hidden flex-wrap gap-2 mt-3">
            <button type="button" className="btn" onClick={() => locate(r.report_id)}><Icon name="my_location" /> Locate on map</button>
            <button type="button" className="btn btn-primary" aria-expanded={activeSelection === r.report_id}
              onClick={() => selectReport(r.report_id)}>
              {activeSelection === r.report_id ? "Close review" : "Review report"}</button>
          </div>
          {activeSelection === r.report_id && <ReviewPanel key={r.report_id + ":" + r.review_version} report={r} refresh={feed.refresh} saved={saved} />}
        </li>)}
      </ul>}
  </section>;
}
