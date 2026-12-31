"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiBase, apiHeaders, type Decision, type FieldReport, type ReviewStatus } from "@/lib/sentinel-api";

function Preview({ path }: { path: string }) {
  const [url, setUrl] = useState("");
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    let objectUrl = "";
    const timer = setTimeout(() => controller.abort(), 15000);
    void fetch(path + "/preview", { headers: apiHeaders(), cache: "no-store", signal: controller.signal })
      .then(async response => {
        if (!response.ok || response.headers.get("content-type") !== "image/jpeg") throw Error();
        const blob = await response.blob();
        if (!controller.signal.aborted) {
          objectUrl = URL.createObjectURL(blob);
          setUrl(objectUrl);
        }
      }).catch(() => setFailed(true)).finally(() => clearTimeout(timer));
    return () => {
      clearTimeout(timer);
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [path]);

  if (failed) return <p role="alert">Image unavailable. Check the original through the reporting team.</p>;
  if (!url) return <p role="status">Loading image…</p>;
  // The protected preview is fetched with the reviewer token and displayed only in memory.
  // eslint-disable-next-line @next/next/no-img-element
  return <img className="max-h-72 rounded-lg object-contain" src={url} alt="Evidence submitted with this report"
    onError={() => setFailed(true)} />;
}

type Clearance = { revision: number; reason: string; reviewer: string; cleared_at: number };
type Action = ReviewStatus | "CLEAR" | "";
type Props = { report: FieldReport; refresh: () => void; saved: (status: ReviewStatus) => void };

export default function ReviewPanel({ report, refresh, saved }: Props) {
  const path = apiBase + "/api/v1/reports/" + encodeURIComponent(report.report_id);
  const [history, setHistory] = useState<Decision[] | null>(null);
  const [reason, setReason] = useState("");
  const [decision, choose] = useState<Action>("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [preview, showPreview] = useState(false);
  const [attempt, retry] = useState(0);
  const [cleared, setCleared] = useState<Clearance[]>([]);
  const road = ["road_blockage", "road_blocked"].includes(report.report_type.trim().toLowerCase());
  const canClear = road && report.review_status === "VERIFIED" && !cleared.some(c => c.revision === report.review_version);
  const pending = report.review_status === "PENDING";

  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    const timer = setTimeout(() => controller.abort(), 12000);
    void fetch(path + "/reviews", { headers: apiHeaders(), cache: "no-store", signal: controller.signal })
      .then(async response => {
        if (response.status === 401 || response.status === 403)
          throw Error("Review access required. Ask your administrator for reports.read and reports.review.");
        if (!response.ok) throw Error();
        const rows: Decision[] = await response.json();
        if (!Array.isArray(rows) || (rows[0]?.revision ?? 0) !== report.review_version ||
            (rows[0]?.status ?? "PENDING") !== report.review_status)
          throw Error("The report changed. Reload before reviewing.");
        if (road) {
          const releases = await fetch(path + "/clearances", {
            headers: apiHeaders(), cache: "no-store", signal: controller.signal
          });
          if (!releases.ok) throw Error();
          const results: Clearance[] = await releases.json();
          if (!Array.isArray(results)) throw Error();
          if (!disposed) setCleared(results);
        }
        if (!disposed) setHistory(rows);
      }).catch(e => {
        if (!disposed) setError(e.name === "Error" && e.message ? e.message : "Cannot load review history.");
      }).finally(() => clearTimeout(timer));
    return () => { disposed = true; clearTimeout(timer); controller.abort(); };
  }, [path, report.review_version, report.review_status, attempt, road]);

  async function submit() {
    if (!decision || !reason.trim() || busy || history === null) return;
    setBusy(true);
    try {
      const clearing = decision === "CLEAR";
      const response = await fetch(path + (clearing ? "/clearances" : "/reviews"), {
        method: "POST", headers: { ...apiHeaders(), "Content-Type": "application/json" },
        signal: AbortSignal.timeout(15000),
        body: JSON.stringify({ status: clearing ? undefined : decision, expected_version: report.review_version, reason: reason.trim() })
      });
      if (response.ok) {
        if (decision === "CLEAR") {
          const event: Clearance = await response.json();
          setCleared([event, ...cleared]); choose(""); setReason(""); refresh();
        } else saved(decision);
        return;
      }
      setError(response.status === 409 ? "Another reviewer updated this report. Reload to see the decision." :
        [401, 403].includes(response.status) ? "Review access denied. Check your session." :
        "Decision was not confirmed. Reload the history before retrying.");
    } catch {
      setError("Connection lost. Reload the history to check whether the decision was saved.");
    } finally { setBusy(false); }
  }

  if (error) return <div className="mt-4 space-y-2 text-sm">
    <p role="alert">{error}</p>
    <button type="button" className="font-bold text-teal-800 underline" onClick={() => {
      setHistory(null); setError(""); choose(""); refresh(); retry(n => n + 1);
    }}>Reload report</button>
  </div>;
  if (!history) return <p role="status">Checking review access…</p>;
  return <div className="mt-4 space-y-4 border-t border-slate-200 pt-4 text-sm">
    {road && <div className="rounded-lg bg-amber-50 p-3 text-amber-950">
      <p>Verification excludes nearby pilot roads from planning. Reopening the review keeps an existing
        exclusion. Record clearance only after independent confirmation that the obstruction was removed.</p>
      <Link href="/roads" className="font-bold underline">Road planner →</Link>
      {cleared.map(c => <div key={c.revision} role="status" className="mt-2 wrap-anywhere">
        <strong>Clearance recorded for revision {c.revision}</strong> · {new Date(c.cleared_at).toLocaleString()}
        <p>{c.reason} · {c.reviewer}</p>
      </div>)}
    </div>}
    {report.image_url ? <div className="space-y-2">
      <button type="button" className="font-bold text-teal-800 underline" aria-expanded={preview}
        onClick={() => showPreview(!preview)}>{preview ? "Hide" : "View"} evidence photo</button>
      {preview && <Preview path={path} />}
    </div> : <p>No photo attached.</p>}
    <div>
      <h4 className="font-bold">Review history</h4>
      {!history.length && <p className="text-slate-600">No decisions recorded.</p>}
      <ol className="space-y-2">
        {history.map(d => <li key={d.revision} className="mt-2 rounded-lg bg-slate-100 p-3 wrap-anywhere">
          <strong>#{d.revision} · {d.status}</strong> · {new Date(d.reviewed_at).toLocaleString()}
          <p>{d.reason}</p><p className="text-xs text-slate-600">Reviewer · {d.reviewer}</p>
        </li>)}
      </ol>
    </div>
    <form className="space-y-3" onSubmit={e => { e.preventDefault(); void submit(); }}>
      <label className="block font-medium">Decision
        <select value={decision} onChange={e => choose(e.target.value as Action)} required disabled={busy}
          className="mt-1 block w-full rounded-lg border border-slate-300 bg-white p-2">
          <option value="">Select a decision</option>
          {pending ? <><option value="VERIFIED">Verify report</option><option value="REJECTED">Reject report</option></>
            : <option value="PENDING">Reopen for review</option>}
          {canClear && <option value="CLEAR">Record road clearance</option>}
        </select>
      </label>
      <label className="block font-medium">Reason
        <textarea value={reason} onChange={e => setReason(e.target.value)} required maxLength={500} disabled={busy}
          placeholder="Describe your checks. Omit names and personal details."
          className="mt-1 block w-full rounded-lg border border-slate-300 p-2" />
      </label>
      <p className="text-xs text-slate-600">Your decision and reason remain in the history. No alert will be sent.</p>
      <button disabled={busy || !decision || !reason.trim()} type="submit"
        className="rounded-lg bg-teal-800 px-4 py-2 font-bold text-white disabled:opacity-50">
        {busy ? "Saving…" : decision === "CLEAR" ? "Confirm road clearance" : "Save decision"}
      </button>
    </form>
  </div>;
}
