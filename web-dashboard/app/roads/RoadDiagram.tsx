import { useState, type MouseEvent } from "react";
import type { MapData, Plan, Point } from "./graph";

type Props = {
  data: MapData; from: string; to: string; plan: Plan | null; active: number;
  change: (end: "from" | "to", id: string) => void;
};

function viewport(points: Point[]) {
  const xs = points.map(p => p[0]), ys = points.map(p => p[1]);
  const x = Math.min(...xs), y = Math.min(...ys);
  const width = Math.max(...xs) - x, height = Math.max(...ys) - y;
  const padding = Math.max(110, Math.max(width, height) * 0.12);
  return [x - padding, y - padding, width + 2 * padding, height + 2 * padding];
}

export default function RoadDiagram({ data, from, to, plan, active, change }: Props) {
  const [wide, setWide] = useState(false);
  const [pick, setPick] = useState<"from" | "to" | null>(null);
  const [hint, setHint] = useState("");
  const stops = [from, to].map(key => data.stops.find(s => s.id === key)!);
  const selected = plan?.routes[active]?.edges ?? [];
  const other = plan?.routes[1 - active]?.edges ?? [];
  const excluded = plan?.closures.flatMap(c => c.edges) ?? [];
  const view = viewport(wide ? data.full : [
    ...stops.map(s => s.xy), ...selected.flatMap(i => data.lines[i]), ...other.flatMap(i => data.lines[i])
  ]);
  const radius = Math.max(view[2], view[3]) * 0.029;
  function click(event: MouseEvent<SVGSVGElement>) {
    const matrix = event.currentTarget.getScreenCTM();
    if (!pick || !matrix) return;
    const p = new DOMPoint(event.clientX, event.clientY).matrixTransform(matrix.inverse());
    const distance = (s: typeof stops[number]) => Math.hypot(s.xy[0] - p.x, s.xy[1] - p.y);
    const nearest = data.stops.reduce((a, b) => distance(a) < distance(b) ? a : b);
    if (distance(nearest) > 100) { setHint("Choose a point within 100 m of a road node."); return; }
    if (nearest.id === (pick === "from" ? to : from)) { setHint("Choose a different endpoint."); return; }
    change(pick, nearest.id);
    setPick(null);
    setHint("");
  }

  return <div>
    <div className="mb-3 flex flex-wrap gap-2 text-xs font-semibold">
      {(["from", "to"] as const).map(end => <button type="button" key={end}
        onClick={() => { setHint(""); setPick(pick === end ? null : end); }}
        aria-pressed={pick === end} className="rounded-lg border border-slate-300 px-3 py-2 aria-pressed:bg-slate-900 aria-pressed:text-white">
        {end === "from" ? "Pick A" : "Pick B"}</button>)}
      <button type="button" className="ml-auto text-teal-800 underline" onClick={() => setWide(!wide)}>
        {wide ? "Fit routes" : "Full network"}</button>
    </div>
    {pick && <p role="status" className="mb-2 text-sm">{hint || "Tap a road to select its nearest node within 100 m."}</p>}
    <div className="relative overflow-hidden rounded-xl bg-[#101f32]">
      <svg aria-label="Gangtok road diagram. Use the start and destination menus to change endpoints."
        role="img" onClick={click} className={"h-[380px] w-full " + (pick ? "cursor-crosshair" : "")}
        viewBox={view.join(" ")} strokeLinejoin="round" strokeLinecap="round" fill="none">
        <path d={data.paths.join("")} vectorEffect="non-scaling-stroke" stroke="#607a92" strokeWidth="1.6" />
        <path d={other.map(i => data.paths[i]).join("")} vectorEffect="non-scaling-stroke"
          stroke="#e3d5ff" strokeWidth="4" strokeDasharray="6 7" />
        <path d={selected.map(i => data.paths[i]).join("")} vectorEffect="non-scaling-stroke"
          stroke="#2dd4bf" strokeWidth="5" />
        <path d={excluded.map(i => data.paths[i]).join("")} vectorEffect="non-scaling-stroke"
          stroke="#ff795f" strokeWidth="6" />
        {stops.map(({ xy: [x, y] }, i) => <g key={i}>
          <circle cx={x} cy={y} r={radius} fill="white" stroke="#172d44" strokeWidth={radius * .16} />
          <text x={x} y={y} dy=".34em" textAnchor="middle" fontSize={radius * 1.2}
            fontWeight="bold" fill="#101f32">{i ? "B" : "A"}</text>
        </g>)}
      </svg>
      <span className="pointer-events-none absolute right-3 top-3 text-xs font-bold text-white">↑ N</span>
      <div className="pointer-events-none flex w-full flex-wrap gap-x-4 bg-slate-950/80 p-3 text-xs font-semibold">
        <span className="text-teal-300">━ Selected</span>
        <span className="text-violet-200">┅ Other</span>
        <span className="text-orange-300">━ Excluded</span>
      </div>
    </div>
  </div>;
}
