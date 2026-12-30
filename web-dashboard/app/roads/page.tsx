"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import { apiBase, apiHeaders, getApi } from "@/lib/sentinel-api";
import { buildMap, routeNames, type Network, type Plan } from "./graph";
import RoadDiagram from "./RoadDiagram";

function Planner({ network }: { network: Network }) {
  const data = useMemo(() => buildMap(network), [network]);
  const [ends, setEnds] = useState({ from: "603492781", to: "1430261902" });
  const [active, select] = useState(0);
  const [attempt, refresh] = useState(0);
  const [plan, show] = useState<Plan | null>(null);
  const [error, fail] = useState("");
  const { from, to } = ends;

  function change(next: typeof ends) {
    setEnds(next); select(0); show(null); fail(""); refresh(n => n + 1);
  }

  useEffect(() => {
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout>;
    let sequence = 0;
    async function poll() {
      clearTimeout(timer);
      const current = ++sequence;
      try {
        const url = apiBase + "/api/v1/roads/plan?" + new URLSearchParams({ from, to });
        const response = await fetch(url, { cache: "no-store", headers: apiHeaders(),
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]) });
        if ([401, 403].includes(response.status)) throw Error("Access denied. Check reports.read in Settings.");
        if (!response.ok) throw Error();
        const result: Plan = await response.json();
        if (result.sourceHash !== network.sourceHash)
          throw Error("Road data changed. Reload this page before planning.");
        if (controller.signal.aborted || current !== sequence) return;
        show(result); fail("");
        select(index => result.routes[index] ? index : 0);
      } catch (e) {
        if (controller.signal.aborted || current !== sequence) return;
        show(null);
        fail(e instanceof Error && e.name === "Error" && e.message ? e.message :
          "Current closure status unavailable. Routes hidden until the next check.");
      } finally {
        if (!controller.signal.aborted && current === sequence && !document.hidden)
          timer = setTimeout(poll, 20000);
      }
    }
    function visibility() {
      clearTimeout(timer); sequence++; show(null);
      if (!document.hidden) void poll();
    }
    document.addEventListener("visibilitychange", visibility);
    void poll();
    return () => {
      controller.abort(); clearTimeout(timer);
      document.removeEventListener("visibilitychange", visibility);
    };
  }, [from, to, network.sourceHash, attempt]);

  return <>
    <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(0,3fr)]">
      <section className="min-w-0 space-y-4 rounded-2xl bg-white p-5 shadow-sm">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-bold">Road endpoints</h2>
          <button className="text-sm font-bold text-teal-800 underline"
            onClick={() => change({ from: to, to: from })}>Swap A and B</button>
        </div>
        {(["from", "to"] as const).map(end => <label key={end} className="block text-sm font-semibold">
          {end === "from" ? "A · Start" : "B · Destination"}
          <select className="mt-1 block w-full truncate rounded-lg border border-slate-300 bg-white p-2 font-normal"
            value={ends[end]} onChange={e => change({ ...ends, [end]: e.target.value })}>
            {data.stops.map(s => <option key={s.id} value={s.id}
              disabled={s.id === (end === "from" ? to : from)}>{s.label}</option>)}
          </select>
        </label>)}
        <div className="flex justify-between gap-2 text-xs text-slate-600">
          <span>{plan ? "Checked " + new Date(plan.checkedAt).toLocaleTimeString() : "No current result"}</span>
          <button className="font-semibold text-teal-800 underline" onClick={() => change(ends)}>Refresh</button>
        </div>
        {error && <p role="alert">{error} <Link className="underline" href="/settings">Settings</Link></p>}
        {!error && !plan && <p role="status">Checking reported road closures…</p>}
        {plan && <div className="space-y-3" aria-live="polite">
          {plan.status === "NO_ROUTE" && <p className="font-bold">No connected route in the current network.</p>}
          {plan.status === "UNMATCHED_BLOCKAGE" &&
            <p className="font-bold text-red-800">Planning paused. A verified blockage could not be matched to a road.</p>}
          {plan.rerouted && <p className="font-semibold text-orange-900">A closure changed the shortest route.</p>}
          {plan.routes.map((route, i) => <button key={i} aria-pressed={active === i}
            className="w-full rounded-xl border border-slate-200 p-3 text-left aria-pressed:border-teal-700 aria-pressed:bg-teal-50"
            onClick={() => select(i)}>
            <span className="flex items-center justify-between gap-2 text-sm font-bold">
              {i ? "Alternative" : "Shortest available"} <span className="text-lg tabular-nums">{route.metres.toLocaleString()} m</span>
            </span>
            <span className="mt-1 block text-sm text-slate-600">{routeNames(network, route)}</span>
          </button>)}
          {plan.routes.length === 1 && <p className="text-sm">No second route found.</p>}
          {plan.routes.length === 2 && <p className="text-xs text-slate-600">The two routes may share sections.</p>}
          <p className="text-sm">Pending blockage reports near the pilot area · {plan.pending}</p>
        </div>}
      </section>
      <section className="min-w-0 rounded-2xl bg-white p-4 shadow-sm">
        <RoadDiagram data={data} plan={plan} from={from} to={to} active={active}
          change={(key, id) => change({ ...ends, [key]: id })} />
        <p className="mt-3 text-xs text-slate-600">
          <a href="https://www.openstreetmap.org/copyright" className="underline">{network.attribution}</a>
          {" · "}<a className="underline" href={network.license}>ODbL 1.0</a>
          {" · "}<a className="underline" href={apiBase + "/api/v1/roads/network"}>Road data</a>
          {" · "}{network.retrieved} · {network.edges.length} segments
        </p>
      </section>
    </div>
    {plan && <section className="space-y-3 rounded-2xl bg-white p-5 text-sm shadow-sm">
      <h2 className="text-lg font-bold">Active blockage reports · {plan.closures.length}</h2>
      <p>All segments within {plan.radiusMetres} m of a verified report are excluded. A reopened report keeps its previous
        exclusion until resolved. Only reported closures are covered. Automatic refresh every 20 seconds.</p>
      {plan.closures.map(c => <article key={c.report} className="border-t border-slate-200 pt-3 wrap-anywhere">
        <strong>{c.edges.length ? [...new Set(c.edges.map(i => network.edges[i].name))].join(", ") +
          " · " + c.edges.length + " excluded" : "No matching road"}</strong>
        <p className="text-slate-600">Verified {new Date(c.verifiedAt).toLocaleString()} · Report {c.report}</p>
      </article>)}
      <Link className="inline-block font-semibold text-teal-800 underline" href="/#reports">Open field report review →</Link>
    </section>}
  </>;
}

export default function RoadsPage() {
  const [network, setNetwork] = useState<Network | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    void getApi<Network>("/api/v1/roads/network", AbortSignal.any([controller.signal, AbortSignal.timeout(15000)]))
      .then(result => {
        const nodes = new Set(result.edges.flatMap(e => [e.a, e.b]));
        if (!nodes.has("603492781") || !nodes.has("1430261902")) throw Error();
        if (!controller.signal.aborted) setNetwork(result);
      }).catch(() => { if (!controller.signal.aborted) setFailed(true); });
    return () => controller.abort();
  }, []);
  return <div className="flex min-h-screen">
    <div className="hidden md:block"><Sidebar /></div>
    <div className="min-w-0 flex-1">
      <TopNavbar title="Road planning" />
      <main className="mx-auto max-w-6xl space-y-5 p-3 md:p-7">
        <div>
          <p className="text-sm font-bold text-teal-800">SIKKIM · PILOT NETWORK</p>
          <h1 className="my-1 text-3xl font-bold tracking-tight">Gangtok road planner</h1>
          <p className="text-sm text-slate-700">Compare distances between mapped road nodes. The initial pair is an example.
            Coverage is partial. Confirm access and conditions with local authorities before travel.</p>
        </div>
        <p className="rounded-xl bg-amber-100 p-3 text-sm text-amber-950">
          Planning exercise only. No live traffic, terrain hazard assessment or emergency navigation.
        </p>
        {failed ? <p role="alert">Road network unavailable. <button className="underline"
          onClick={() => window.location.reload()}>Retry</button></p> :
          network ? <Planner network={network} /> : <p role="status">Loading the road network…</p>}
      </main>
    </div>
  </div>;
}
