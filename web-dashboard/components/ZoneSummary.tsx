import Link from "next/link";
import { type Feed } from "@/lib/command-feed";
import type { Zone } from "@/lib/sentinel-api";
import { FeedProblem, FeedIndicator, EmptyState } from "./CommandUI";
import { Icon } from "./Sidebar";

const mm = (value: number | null | undefined) => value != null && Number.isFinite(value) ? value.toFixed(1) + " mm" : "—";

export default function ZoneSummary({ feed, focus }: { feed: Feed<Zone>; focus: (zone: Zone) => void }) {
  return <section className="panel">
    <div className="panel-header"><div><h2>Pilot zone conditions</h2><p>Model estimates, not on-site readings</p></div>
      <FeedIndicator status={feed.status} updated={feed.updated} /></div>
    {feed.status !== "ready" ? <div className="panel-body"><FeedProblem status={feed.status} subject="zone conditions" retry={feed.refresh} /></div>
      : !feed.data.length ? <div className="panel-body"><EmptyState title="No zones returned" /></div>
      : feed.data.map(zone => {
        const rank = zone.susceptibility_source === "NASA_GSFC_GLOBAL_2017" &&
          zone.susceptibility_scale === "CENTRE_PIXEL_ORDINAL_1_TO_5" ? zone.baseline_susceptibility : null;
        return <article key={zone.zone_id} className="px-4 py-3 panel-rule">
          <div className="flex items-center justify-between gap-2 mb-2">
            <strong className="text-sm">{zone.zone_id}</strong>
            <button type="button" className="text-link flex items-center gap-1" onClick={() => focus(zone)}>
              <Icon name="my_location" className="!text-[16px]" /> Locate
            </button>
          </div>
          <div className="flex flex-wrap items-center gap-2 mb-2">
            <span className="status-pill status-rejected">{zone.operational_priority === "UNASSESSED" ? "Unassessed" : zone.operational_priority}</span>
            <span className="text-xs text-slate-600">Feed: {zone.environment?.status || "Unavailable"}</span>
          </div>
          <dl className="grid grid-cols-2 gap-2 text-xs text-slate-600">
            <div><dt>NASA centre rank</dt><dd className="mt-1 text-sm font-bold text-slate-800">{rank != null ? rank + " / 5" : "—"}</dd></div>
            <div><dt>Rain past 24h</dt><dd className="mt-1 text-sm font-bold text-slate-800">{mm(zone.environment?.liquid_24h_mm)}</dd></div>
          </dl>
          <details className="mt-3 text-xs text-slate-600">
            <summary className="cursor-pointer font-semibold text-teal-800">Evidence details</summary>
            <div className="mt-2 space-y-1">
              <p>Rain past 72h · {mm(zone.environment?.liquid_72h_mm)}</p>
              <p>Next 24h forecast · {mm(zone.environment?.forecast_liquid_24h_mm)}</p>
              <p>Elevation · {zone.environment?.elevation_m?.toFixed(0) ?? "—"} m</p>
              <p>Retrieved · {zone.environment?.retrieved_at ? new Date(zone.environment.retrieved_at * 1000).toISOString() : "never"}</p>
              <p>Experimental estimate · {zone.experimental_probability == null ? "Unavailable" :
                (100 * zone.experimental_probability).toFixed(1) + "% · " + zone.model_version}</p>
              <p>Experimental estimates do not trigger warnings.</p>
            </div>
          </details>
        </article>;
      })}
    <div className="panel-body panel-rule text-xs text-slate-600">
      Static susceptibility ranks are not warning levels. Weather: <a className="underline" href="https://open-meteo.com/">Open-Meteo</a>.
      Elevation: <a className="underline" href="https://open-meteo.com/en/docs/elevation-api">Copernicus DEM via Open-Meteo</a>.
      <Link className="mt-2 block text-link" href="/risk-assessment">Explore district records and susceptibility →</Link>
    </div>
  </section>;
}
