"use client";

import { useState } from "react";
import { useZones, type Feed } from "@/lib/command-feed";
import type { FieldReport } from "@/lib/sentinel-api";
import LiveRiskMap, { type MapFocus } from "./LiveRiskMap";
import { Icon } from "./Sidebar";
import CivicMark from "./CivicMark";

const noReports: Feed<FieldReport> = {
  data: [], status: "denied", updated: null, refresh: () => {},
};

export default function PublicPreview() {
  const zones = useZones();
  const [focus, setFocus] = useState<MapFocus | null>(null);
  return <main className="preview-workspace">
    <header className="preview-masthead">
      <div className="preview-masthead-inner">
        <div className="preview-brand"><span className="brand-symbol"><CivicMark /></span>
          <div><strong>NER Sentinel</strong><span>Disaster intelligence</span></div></div>
        <span className="research-status"><span /> Read-only preview</span>
      </div>
    </header>
    <div className="preview-content section-stack">
      <section className="preview-intro">
        <div><p className="eyebrow">Sikkim · Pilot monitoring</p><h1>Gangtok situation overview</h1>
          <p>Explore public pilot zones and the mapped road network. Officer reviews and alerts require an authenticated workspace.</p></div>
        <button className="btn btn-primary" type="button" onClick={zones.refresh}><Icon name="refresh" /> Refresh data</button>
      </section>
      <div className="preview-caution"><Icon name="info" /><span>Sample boundaries for research. This preview cannot issue emergency warnings.</span></div>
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
    </div>
  </main>;
}
