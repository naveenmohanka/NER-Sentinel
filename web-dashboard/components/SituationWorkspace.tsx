"use client";

import Link from "next/link";
import { useCallback, useMemo, useState } from "react";
import { useReports, useZones, useAlerts, reportCount, reportLabel } from "@/lib/command-feed";
import { PageHeading, Metric, RouteCard } from "./CommandUI";
import LiveRiskMap, { type MapFocus } from "./LiveRiskMap";
import ActiveIncidentsLog from "./ActiveIncidentsLog";
import ZoneSummary from "./ZoneSummary";
import { Icon } from "./Sidebar";
import OfficerAttention from "./OfficerAttention";

type Selection = { type: "report" | "zone"; id: string } | null;

export default function SituationWorkspace({ live = false }: { live?: boolean }) {
  const reports = useReports();
  const zones = useZones();
  const alerts = useAlerts();
  const [selection, select] = useState<Selection>(null);
  const locate = useCallback((id: string) => {
    select({ type: "report", id });
    document.getElementById("zone-map")?.scrollIntoView({ block: "start" });
  }, []);
  const focus = useMemo<MapFocus | null>(() => {
    if (selection?.type === "report") {
      const r = reports.data.find(row => row.report_id === selection.id);
      if (r) return { key: r.report_id, lat: r.lat, lng: r.lng, name: reportLabel(r.report_type), status: r.review_status };
    } else if (selection?.type === "zone") {
      const zone = zones.data.find(row => row.zone_id === selection.id);
      if (zone) return { key: zone.zone_id, ...zone.center, name: zone.zone_id };
    }
    return null;
  }, [selection, reports.data, zones.data]);

  return <div className="section-stack">
    <div>
      <PageHeading eyebrow="Monitoring · Gangtok pilot" title={live ? "Live situation" : "Situation overview"} description={live
        ? "Inspect submitted field positions, filter incident reports and review their evidence."
        : "Monitor incoming field reports, pilot-zone conditions and officer review activity."}>
        <a className="btn" href="#reports"><Icon name="fact_check" /> Review queue</a>
        <button type="button" className="btn" onClick={() => { reports.refresh(); zones.refresh(); alerts.refresh(); }}><Icon name="refresh" /> Refresh</button>
        <Link className="btn btn-report" href="/report-hazard"><Icon name="add_circle" /> Report hazard</Link>
      </PageHeading>
      <div className="metric-grid">
        <Metric label="Field reports" value={reportCount(reports)} icon="assignment" detail="Received by backend" tone="blue" />
        <Metric label="Pending review" value={reportCount(reports, "PENDING")} icon="pending_actions" detail="Awaiting an officer decision" tone="amber" />
        <Metric label="Verified reports" value={reportCount(reports, "VERIFIED")} icon="task_alt" detail="Reviewed field reports" />
        <Metric label="Pilot zones" value={zones.status === "ready" ? zones.data.length : "—"} icon="location_on" detail="Sample Gangtok boundaries" tone="slate" />
      </div>
      {!live && <OfficerAttention feed={alerts} />}
      <div className={live ? "section-stack" : "overview-grid"}>
        <LiveRiskMap zones={zones} reports={reports} focus={focus} selectReport={id => select({ type: "report", id })} clearFocus={() => select(null)} />
        {!live && <div className="section-stack">
          <ZoneSummary feed={zones} focus={zone => select({ type: "zone", id: zone.zone_id })} />
          <section className="panel">
            <div className="panel-header"><h2>Response tools</h2></div>
            <RouteCard href="/roads" icon="route" title="Road planning" detail="Compare mapped road alternatives." />
            <RouteCard href="/alerts-status" icon="notifications" title="Officer alert review" detail="Review candidates before publication." />
          </section>
        </div>}
      </div>
    </div>
    <ActiveIncidentsLog feed={reports} locate={locate} locatedId={selection?.type === "report" ? selection.id : undefined}
      initialFilter={live ? "ALL" : "PENDING"} />
  </div>;
}
