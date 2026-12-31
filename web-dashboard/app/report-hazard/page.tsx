"use client";

import { useRef, useState } from "react";
import Link from "next/link";
import { apiBase, apiHeaders } from "@/lib/sentinel-api";
import { PageHeading } from "@/components/CommandUI";
import { Icon } from "@/components/Sidebar";

const kinds = [
  ["LANDSLIDE", "Landslide"], ["ROAD_BLOCKED", "Road blockage"], ["SLOPE_CRACK", "Slope crack"], ["OTHER", "Other incident"]
];

export default function ReportHazardPage() {
  const [type, setType] = useState("LANDSLIDE");
  const [lat, setLat] = useState("");
  const [lng, setLng] = useState("");
  const [image, setImage] = useState<File | null>(null);
  const [status, setStatus] = useState("");
  const [receipt, setReceipt] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const id = useRef<string | null>(null);
  const captured = useRef(0);
  const picker = useRef<HTMLInputElement>(null);
  const edit = () => { id.current = null; captured.current = 0; setReceipt(null); setStatus(""); };

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    if (busy || receipt) return;
    if (!lat.trim() || !lng.trim() || !Number.isFinite(+lat) || !Number.isFinite(+lng) ||
        Math.abs(+lat) > 90 || Math.abs(+lng) > 180) {
      setStatus("Enter valid latitude and longitude."); return;
    }
    setBusy(true); setStatus("");
    try {
      id.current ??= crypto.randomUUID();
      captured.current ||= Date.now();
      const fields = { client_report_id: id.current, device_id: "web-dashboard", lat: +lat, lng: +lng,
        report_type: type, timestamp: captured.current, offline_synced: false };
      let body: BodyInit = JSON.stringify(fields);
      let headers = { ...apiHeaders(), "Content-Type": "application/json" } as Record<string, string>;
      if (image) {
        const form = new FormData();
        for (const [key, value] of Object.entries(fields)) form.append(key, String(value));
        form.append("image", image);
        body = form; headers = apiHeaders();
      }
      const response = await fetch(apiBase + "/api/v1/reports", { method: "POST", headers, body,
        signal: AbortSignal.timeout(20000) });
      if (!response.ok) throw Error("HTTP " + response.status);
      const result = await response.json();
      if (result.success !== true || typeof result.report_id !== "string") throw Error("Invalid response");
      setReceipt(result.report_id);
    } catch (error) {
      setStatus("Submission not confirmed. Keep the same fields when retrying to preserve the report ID. " +
        (error instanceof Error && /^HTTP \d+$/.test(error.message) ? error.message : ""));
    } finally { setBusy(false); }
  }

  return <>
    <PageHeading title="Report an incident" description="Submit a field observation for officer review. This is not an emergency call.">
      <Link className="btn" href="/#reports"><Icon name="fact_check" /> Review queue</Link>
    </PageHeading>
    <div className="grid gap-5 xl:grid-cols-[minmax(0,1.6fr)_minmax(0,1fr)] items-start">
      <section className="panel">
        <div className="panel-header"><div><h2>Incident details</h2><p>Choose the type and report location.</p></div></div>
        <form onSubmit={submit} className="panel-body panel-rule space-y-5">
          <fieldset disabled={busy || !!receipt} className="space-y-4">
            <label className="field-label">Incident type
              <select className="form-control" value={type} onChange={e => { edit(); setType(e.target.value); }}>
                {kinds.map(([code, label]) => <option key={code} value={code}>{label}</option>)}
              </select>
            </label>
            <div className="grid gap-3 sm:grid-cols-2">
              <label className="field-label">Latitude
                <input className="form-control" type="number" step="any" min={-90} max={90} required
                  placeholder="e.g. 27.3314" value={lat} onChange={e => { edit(); setLat(e.target.value); }} />
              </label>
              <label className="field-label">Longitude
                <input className="form-control" type="number" step="any" min={-180} max={180} required
                  placeholder="e.g. 88.6138" value={lng} onChange={e => { edit(); setLng(e.target.value); }} />
              </label>
            </div>
            <label className="field-label">Evidence photo (optional)
              <input ref={picker} type="file" accept="image/jpeg,image/png" className="form-control"
                onChange={e => {
                  const file = e.target.files?.[0] || null;
                  edit();
                  if (file && (!["image/jpeg", "image/png"].includes(file.type) || file.size > 10 * 1024 * 1024 || file.size === 0)) {
                    setImage(null); e.target.value = ""; setStatus("Choose a JPEG or PNG photo up to 10 MB.");
                  } else setImage(file);
                }} />
            </label>
            {image && <button type="button" className="text-link" onClick={() => {
              edit(); setImage(null); if (picker.current) picker.current.value = "";
            }}>Remove attachment</button>}
            <p className="text-xs text-slate-600">Attach only evidence you are permitted to share. Do not include faces or personal details.</p>
          </fieldset>
          {status && <p role="alert" className="notice">{status}</p>}
          {receipt ? <div role="status" className="p-4 rounded-xl border border-teal-200 bg-teal-50 space-y-2">
            <p className="font-bold text-teal-900 flex items-center gap-2"><Icon name="check_circle" /> Report received</p>
            <p className="text-xs text-teal-900 wrap-anywhere">ID {receipt} · Pending officer review</p>
            <div className="flex flex-wrap gap-2">
              <Link href="/#reports" className="btn">View review queue</Link>
              <button type="button" className="btn btn-primary" onClick={() => {
                edit(); setLat(""); setLng(""); setImage(null); if (picker.current) picker.current.value = "";
              }}>New report</button>
            </div>
          </div> : <button disabled={busy} type="submit" className="btn btn-report w-full sm:w-auto">
            <Icon name="send" /> {busy ? "Submitting…" : "Submit report"}
          </button>}
        </form>
      </section>
      <section className="panel">
        <div className="panel-header"><h2>What happens next</h2></div>
        <div className="panel-body panel-rule space-y-4">
          {[["assignment", "Report received", "A pending report is created when the backend confirms receipt."],
            ["fact_check", "Officer review", "An authorized reviewer checks the evidence and records a reason."],
            ["notifications", "Alert review if eligible", "Only a verified pilot-zone landslide or road blockage can create a candidate notice."]].map(([icon, title, detail]) =>
            <div key={title} className="flex items-start gap-3"><span className="report-icon"><Icon name={icon} /></span>
              <div><strong className="text-sm">{title}</strong><p className="mt-1 text-xs text-slate-600">{detail}</p></div></div>)}
          <p className="notice">Report from a safe place. For immediate help, follow official local emergency guidance.</p>
        </div>
      </section>
    </div>
  </>;
}
