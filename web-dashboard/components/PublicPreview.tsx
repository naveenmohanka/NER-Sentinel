"use client";

import { useState } from "react";
import { useZones, type Feed } from "@/lib/command-feed";
import type { FieldReport } from "@/lib/sentinel-api";
import LiveRiskMap, { type MapFocus } from "./LiveRiskMap";
import { Icon } from "./Sidebar";
import CivicMark from "./CivicMark";
import { FeedIndicator } from "./CommandUI";

const noReports: Feed<FieldReport> = {
  data: [], status: "denied", updated: null, refresh: () => {},
};

export default function PublicPreview() {
  const zones = useZones();
  const [focus, setFocus] = useState<MapFocus | null>(null);
  const ready = zones.status === "ready";
  return <main className="preview-workspace">
    <header className="preview-masthead">
      <div className="preview-masthead-inner">
        <a className="preview-brand" href="#overview"><span className="brand-symbol"><CivicMark /></span>
          <div><strong>NER Sentinel</strong><span>Disaster intelligence</span></div></a>
        <nav className="preview-nav" aria-label="Dashboard sections">
          <a href="#overview">Overview</a><a href="#zone-map">Situation map</a><a href="#pilot-zones">Pilot zones</a>
        </nav>
        <span className="research-status"><span /> Read-only preview</span>
      </div>
    </header>
    <div className="preview-content section-stack" id="overview">
      <section className="preview-intro">
        <div className="preview-intro-copy">
          <p className="eyebrow"><Icon name="location_on" /> Sikkim · Pilot monitoring</p>
          <h1>Gangtok situation overview</h1>
          <p>Explore the pilot area, mapped roads and available zone information.</p>
        </div>
        <button className="btn btn-primary" type="button" onClick={zones.refresh}><Icon name="refresh" /> Refresh data</button>
      </section>
      <div className="preview-summary" aria-label="Preview data overview">
        <div className="preview-stat"><span className="preview-stat-icon"><Icon name="map" /></span>
          <div><span>Pilot zones</span><strong>{ready ? zones.data.length : "—"}</strong></div></div>
        <div className="preview-stat"><span className="preview-stat-icon"><Icon name="location_on" /></span>
          <div><span>Coverage</span><strong>Gangtok</strong></div></div>
        <div className="preview-stat"><span className="preview-stat-icon"><Icon name="sync" /></span>
          <div><span>Zone connection</span><strong>{ready ? "Connected" : zones.status === "loading" ? "Connecting" : "Unavailable"}</strong></div></div>
      </div>
      <div className="preview-caution"><Icon name="info" /><span>Research preview with sample boundaries. Official alerts and officer actions are unavailable here. Follow local authority guidance.</span></div>
      <LiveRiskMap zones={zones} reports={noReports} focus={focus} publicView selectReport={() => {}}
        clearFocus={() => setFocus(null)} />
      <section className="panel" id="pilot-zones">
        <div className="panel-header"><div><h2>Pilot zone overview</h2><p>Sample areas, not official warning levels</p></div>
          <FeedIndicator status={zones.status} updated={zones.updated} /></div>
        {zones.status === "loading" ? <p className="panel-body" role="status">Loading public zones…</p>
          : !ready ? <div className="panel-body" role="status">Zone data unavailable. <button className="btn" onClick={zones.refresh}>Retry</button></div>
          : zones.data.length === 0 ? <p className="panel-body">No zones returned.</p>
          : <div className="preview-zone-grid">{zones.data.map(zone => <article className={"preview-zone " + (focus?.key === zone.zone_id ? "selected-zone" : "")} key={zone.zone_id}>
            <div className="preview-zone-title"><span className="report-icon"><Icon name="location_on" /></span>
              <strong>{zone.zone_id}</strong></div>
            <p>Assessment mode · {zone.assessment_mode || "Unavailable"}</p>
            <button type="button" className="btn" aria-pressed={focus?.key === zone.zone_id} onClick={() => {
              setFocus({ ...zone.center, name: zone.zone_id, key: zone.zone_id });
              document.getElementById("zone-map")?.scrollIntoView({ block: "start" });
            }}><Icon name="my_location" /> Locate on map</button>
          </article>)}</div>}
      </section>
    </div>
  </main>;
}
