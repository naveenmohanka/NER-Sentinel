"use client";

import { useRef, useState } from "react";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import { apiBase, apiHeaders } from "@/lib/sentinel-api";

export default function ReportHazardPage() {
  const [type, setType] = useState("LANDSLIDE");
  const [lat, setLat] = useState("");
  const [lng, setLng] = useState("");
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const id = useRef<string | null>(null);
  const edit = () => { id.current = null; };
  async function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!lat.trim() || !lng.trim() || !Number.isFinite(+lat) || !Number.isFinite(+lng) ||
        Math.abs(+lat) > 90 || Math.abs(+lng) > 180) {
      setStatus("Enter valid coordinates."); return;
    }
    setBusy(true);
    try {
      id.current ??= crypto.randomUUID();
      const response = await fetch(apiBase + "/api/v1/reports", {
        method: "POST", headers: { ...apiHeaders(), "Content-Type": "application/json" },
        body: JSON.stringify({ client_report_id: id.current, device_id: "web-dashboard",
          lat: +lat, lng: +lng, report_type: type, timestamp: captured.current, offline_synced: false })
      });
      if (!response.ok) throw new Error("HTTP " + response.status);
      const receipt = await response.json();
      setStatus("Received report " + receipt.report_id);
      id.current = null;
      captured.current = Date.now();
    } catch (error) {
      setStatus("Submission not confirmed. Retry with the same report ID. " + String(error));
    } finally { setBusy(false); }
  }
  const captured = useRef(Date.now());
  return <div className="flex min-h-screen bg-[#f6f3f5]">
    <Sidebar /><div className="flex-1 min-w-0">
      <TopNavbar title="Report hazard" />
      <main className="p-6 space-y-4">
        <h2 className="text-2xl font-bold">Field hazard report</h2>
        <form onSubmit={submit} className="space-y-3 max-w-lg">
          <label className="block">Incident type
            <select value={type} onChange={e => { edit(); setType(e.target.value); captured.current = Date.now(); }}
              className="block border rounded p-2 w-full">
              {["LANDSLIDE", "ROAD_BLOCKED", "SLOPE_CRACK", "OTHER"].map(t => <option key={t}>{t}</option>)}
            </select>
          </label>
          {([["Latitude", lat, setLat], ["Longitude", lng, setLng]] as const).map(([label, value, setter]) =>
            <label key={label} className="block">{label}
              <input type="number" step="any" required value={value}
                onChange={e => { edit(); setter(e.target.value); captured.current = Date.now(); }}
                className="block border rounded p-2 w-full" />
            </label>)}
          <button disabled={busy} className="bg-slate-800 text-white rounded px-4 py-2">
            {busy ? "Submitting" : "Submit report"}
          </button>
        </form>
        <p role="status">{status}</p>
      </main>
    </div>
  </div>;
}
