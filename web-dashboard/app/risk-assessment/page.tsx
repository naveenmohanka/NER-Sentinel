"use client";

import { useEffect, useState } from "react";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import { getApi } from "@/lib/sentinel-api";
import Susceptibility, { type Grid } from "./Susceptibility";

type Run = {
  day: string; run_utc: number; grid_lat: number; grid_lon: number;
  total_mm: number; hourly_mm: number[]; url: string;
};
type Evidence = {
  retrieved: string; grid: Grid; anchor: [number, number]; runs: Run[];
  gsi: Record<string, string>; sources: Record<string, string>;
  records: Array<{
    event_day: string | null; published: string; approx_time_ist?: string;
    place: string; summary: string; source_id: string;
  }>;
};

function dateLabel(day: string) {
  return new Date(day + "T00:00:00Z").toLocaleDateString("en-IN", {
    day: "numeric", month: "short", year: "numeric", timeZone: "UTC"
  });
}

function Archive({ data }: { data: Evidence }) {
  const [index, setIndex] = useState(0);
  const run = data.runs[index];
  const records = data.records.filter(r => (r.event_day ?? r.published) === run.day);
  const peak = Math.max(1, ...data.runs.flatMap(r => r.hourly_mm));
  return <section className="rounded-2xl bg-white p-5 shadow-sm">
    <h2 className="text-lg font-bold">District records &amp; weather archive</h2>
    <p className="mt-1 text-sm text-slate-600">Choose a date. When the event date is unknown, entries appear under publication date.</p>
    <label className="my-4 block text-sm font-medium">Reference date
      <select className="mt-1 block w-full rounded-lg border border-slate-300 bg-white p-2"
        value={index} onChange={e => setIndex(Number(e.target.value))}>
        {data.runs.map((r, i) => <option key={r.day} value={i}>{dateLabel(r.day)}
          {data.records.some(item => item.event_day === r.day) ? " · event" : " · publication only"}
        </option>)}
      </select>
    </label>
    <div className="divide-y divide-slate-200" aria-live="polite">
      {records.map(r => <article key={r.place + r.source_id} className="py-3">
        <h3 className="font-bold">{r.place}</h3>
        <p className="text-sm text-slate-600">{r.summary}</p>
        <p className="mt-2 text-xs font-medium">
          {r.event_day ? "Event · " + dateLabel(r.event_day) : "Event date unknown"}
          {r.approx_time_ist && " around " + r.approx_time_ist + " IST"}{" · "}
          <a href={data.sources[r.source_id]} className="text-teal-800 underline">DDMA release · {dateLabel(r.published)}</a>
        </p>
      </article>)}
    </div>
    <div className="mt-4 rounded-xl bg-slate-900 p-4 text-white">
      <p className="text-xs font-semibold tracking-wider text-teal-200">ECMWF IFS · 24H MODEL PRECIPITATION</p>
      <p className="mt-1 text-3xl font-bold tabular-nums">{run.total_mm.toFixed(1)} mm</p>
      <p className="text-xs text-slate-300">Run initialized {new Date(run.run_utc * 1000).toISOString().slice(0, 16).replace("T", " ")} UTC</p>
      <div className="mt-4 flex h-24 items-end gap-1 border-b border-slate-400" aria-hidden="true">
        {run.hourly_mm.map((mm, h) => <div key={h} className="flex-1 rounded-t-sm bg-teal-300"
          title={h + ":30 IST start · " + mm + " mm"} style={{ height: (100 * mm / peak) + "%" }} />)}
      </div>
      <div className="mt-1 flex justify-between text-xs text-slate-300"><span>00:30 IST</span><span>12:30</span><span>00:30 +1 day</span></div>
      <details className="mt-3 text-xs">
        <summary className="cursor-pointer">Hourly amounts · scale 0–{peak} mm</summary>
        <ul className="mt-2 grid grid-cols-2 gap-1 tabular-nums">
          {run.hourly_mm.map((mm, h) => <li key={h}>{h}:30 IST · {mm} mm</li>)}
        </ul>
      </details>
    </div>
    <p className="mt-3 text-sm text-slate-600">
      All dates use one Gangtok model grid point ({run.grid_lat}° N, {run.grid_lon}° E).
      Totals include snow water equivalent. The archive includes hindcasts. Site measurements
      and original forecast delivery times are unavailable.
    </p>
    <p className="mt-3 text-xs text-teal-800">
      <a className="underline" href={run.url}>ECMWF via Open-Meteo · hourly source</a>
      {" · "}<a className="underline" href="https://creativecommons.org/licenses/by/4.0/">CC BY 4.0</a>
    </p>
  </section>;
}

function EvidenceView() {
  const [data, setData] = useState<Evidence | null>(null);
  const [failed, setFailed] = useState(false);
  const [attempt, retry] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    const timer = setTimeout(() => controller.abort(), 15000);
    getApi<Evidence>("/api/v1/evidence/gangtok", controller.signal).then(result => {
      if (!result.runs?.length || !result.records?.length || !result.grid?.rows?.[0]?.length ||
          !result.runs.every(r => r.hourly_mm?.length === 24)) throw new Error("Incomplete archive");
      if (!disposed) setData(result);
    }).catch(() => { if (!disposed) setFailed(true); }).finally(() => clearTimeout(timer));
    return () => { disposed = true; clearTimeout(timer); controller.abort(); };
  }, [attempt]);
  if (failed) return <p role="alert">Archive unavailable. <button className="underline" onClick={() => {
    setFailed(false); retry(n => n + 1);
  }}>Try again</button></p>;
  if (!data) return <p role="status">Loading Gangtok records…</p>;
  return <>
    <div>
      <p className="text-sm font-semibold text-teal-800">SIKKIM · Snapshot {dateLabel(data.retrieved)}</p>
      <h1 className="mt-1 text-3xl font-bold tracking-tight">Gangtok landslide records</h1>
      <p className="mt-2">{data.records.length} entries from {Object.keys(data.sources).length} district releases.
        Only {data.records.filter(r => r.event_day).length} entries have a documented event date.
        Historical reference only. No current hazard assessment or dispatch.</p>
    </div>
    <div className="grid items-start gap-5 xl:grid-cols-2">
      <Archive data={data} />
      <Susceptibility grid={data.grid} anchor={data.anchor} />
    </div>
    <section className="rounded-2xl bg-white p-5 shadow-sm">
      <h2 className="text-lg font-bold">Geological Survey of India · Sikkim corridor maps</h2>
      <p className="mb-4 text-sm text-slate-600">These 1:10,000 susceptibility sheets open separately from the NASA grid.</p>
      <div className="grid gap-3 md:grid-cols-2">
        {Object.entries(data.gsi).map(([name, url]) =>
          <a key={name} className="text-sm font-medium text-teal-800 underline" href={url}>{name} (PDF)</a>)}
      </div>
    </section>
  </>;
}

export default function RiskAssessmentPage() {
  return <div className="flex min-h-screen">
    <div className="hidden md:block"><Sidebar /></div>
    <div className="min-w-0 flex-1">
      <TopNavbar title="Risk Assessment" />
      <main className="mx-auto max-w-6xl space-y-5 p-4 md:p-8"><EvidenceView /></main>
    </div>
  </div>;
}
