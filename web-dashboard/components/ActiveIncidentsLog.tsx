"use client";

import { useEffect, useState } from "react";
import { getApi, type FieldReport } from "@/lib/sentinel-api";

export default function ActiveIncidentsLog() {
  const [reports, setReports] = useState<FieldReport[]>([]);
  const [status, setStatus] = useState("Loading");
  const [updated, setUpdated] = useState<Date | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    let busy = false;
    async function poll() {
      if (busy) return;
      busy = true;
      try {
        const data = await getApi<FieldReport[]>("/api/v1/reports", controller.signal);
        if (!Array.isArray(data)) throw new Error("Invalid report response");
        if (controller.signal.aborted) return;
        setReports(data);
        setUpdated(new Date());
        setStatus("Connected");
      } catch {
        if (!controller.signal.aborted) setStatus("Disconnected · data may be stale");
      } finally { busy = false; }
    }
    void poll();
    const timer = setInterval(poll, 15000);
    return () => { controller.abort(); clearInterval(timer); };
  }, []);

  return <section className="rounded-2xl bg-white p-4 shadow-sm space-y-3">
    <h2 className="text-xl font-bold">Field reports</h2>
    <p role="status">{status} · Last received {updated ? updated.toLocaleString() : "never"}</p>
    {status === "Connected" && reports.length === 0 && <p>No reports received.</p>}
    <ul className="space-y-2">
      {reports.map(r => <li key={r.report_id} className="border rounded-lg p-3">
        <strong>{r.report_type}</strong> · {r.zone_id || "Outside sample zones"}
        <div>{r.lat}, {r.lng} · {new Date(r.timestamp).toLocaleString()}</div>
        <div className="text-xs">Report {r.report_id} · Awaiting verification</div>
      </li>)}
    </ul>
  </section>;
}
