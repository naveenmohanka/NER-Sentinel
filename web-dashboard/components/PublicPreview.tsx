"use client";

import { useState } from "react";
import { useZones, type Feed } from "@/lib/command-feed";
import type { FieldReport } from "@/lib/sentinel-api";
import LiveRiskMap, { type MapFocus } from "./LiveRiskMap";
import { Icon } from "./Sidebar";

const noReports: Feed<FieldReport> = {
  data: [], status: "denied", updated: null, refresh: () => {},
};

export default function PublicPreview() {
  const zones = useZones();
  const [focus, setFocus] = useState<MapFocus | null>(null);
  return <main className="mx-auto max-w-[1500px] p-4 md:p-8 section-stack">
    <header className="panel panel-body">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <span className="brand-symbol"><Icon name="shield" /></span>
          <div><p className="text-sm font-semibold text-teal-800">NER Sentinel</p>
            <h1 className="text-2xl font-bold">Gangtok situation preview</h1></div>
        </div>
        <span className="research-status"><span /> Read-only preview</span>
      </div>
      <p className="mt-3 text-sm text-slate-600">Sample pilot boundaries and public reference data.
        Officer review, reports and notifications require an authenticated deployment.
        This preview cannot issue emergency warnings.</p>
      <button className="btn mt-3" type="button" onClick={zones.refresh}><Icon name="refresh" /> Refresh zones</button>
    </header>
    <LiveRiskMap zones={zones} reports={noReports} focus={focus} selectReport={() => {}}
      clearFocus={() => setFocus(null)} />
    <section className="panel">
      <div className="panel-header"><div><h2>Pilot zones</h2><p>Sample areas, not official warning levels</p></div></div>
      {zones.status === "loading" ? <p className="panel-body" role="status">Loading public zones…</p>
        : zones.status !== "ready" ? <p className="panel-body" role="status">Zone data unavailable. Use Refresh zones to retry.</p>
        : zones.data.length === 0 ? <p className="panel-body">No zones returned.</p>
        : zones.data.map(zone => <article className="panel-body panel-rule" key={zone.zone_id}>
          <div className="flex items-center justify-between gap-2">
            <strong>{zone.zone_id}</strong>
            <button type="button" className="btn" onClick={() => {
              setFocus({ ...zone.center, name: zone.zone_id, key: zone.zone_id });
              document.getElementById("zone-map")?.scrollIntoView({ block: "start" });
            }}>Locate</button>
          </div>
          <p className="text-sm text-slate-600">Assessment: {zone.assessment_mode || "Unavailable"}</p>
        </article>)}
    </section>
  </main>;
}
