import { useState } from "react";

export type Grid = { west: number; north: number; step: number; rows: number[][]; url: string };
const shades = ["#eff6ff", "#c7d2fe", "#a5b4fc", "#7165bc", "#382965"];
const labels = ["Very low", "Low", "Moderate", "High", "Very high"];

export default function Susceptibility({ grid, anchor }: { grid: Grid; anchor: [number, number] }) {
  const { rows, west, north, step } = grid;
  const width = rows[0].length;
  const x = (anchor[1] - west) / step;
  const y = (north - anchor[0]) / step;
  const [cell, select] = useState([Math.floor(x), Math.floor(y)]);
  const [col, row] = cell;
  const value = rows[row][col];

  return <section className="rounded-2xl bg-white p-5 shadow-sm">
    <h2 className="text-lg font-bold">Static susceptibility</h2>
    <p className="mb-4 text-sm text-slate-600">NASA GSFC · 30 arcseconds · North up</p>
    <div className="mx-auto max-w-sm text-xs tabular-nums">
      <div className="mb-1 flex justify-between"><span>{north.toFixed(4)}° N</span><span>↑ N</span></div>
      <svg viewBox={'0 0 ' + width + ' ' + rows.length} tabIndex={0} role="group"
        aria-label="Explore grid with arrow keys or select a cell. The dot marks the Gangtok weather request."
        className="w-full cursor-crosshair rounded-md focus:outline-teal-600"
        onKeyDown={event => {
          const delta: Record<string, number[]> = {
            ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1]
          };
          const move = delta[event.key];
          if (!move) return;
          event.preventDefault();
          if (rows[row + move[1]]?.[col + move[0]]) select([col + move[0], row + move[1]]);
        }}>
        {rows.map((line, j) => line.map((rank, i) =>
          <rect key={j * width + i} x={i} y={j} width="1" height="1"
            fill={shades[rank - 1]} stroke="#fff" strokeOpacity=".25" strokeWidth=".025"
            onClick={() => select([i, j])} />))}
        <circle cx={x} cy={y} r=".2" fill="#2dd4bf" stroke="white" strokeWidth=".07" pointerEvents="none" />
        <rect x={col + .05} y={row + .05} width=".9" height=".9" fill="none"
          stroke="#fde047" strokeWidth=".1" pointerEvents="none" />
      </svg>
      <div className="mt-1 flex justify-between"><span>{west.toFixed(4)}° E</span>
        <span>{(north - step * rows.length).toFixed(4)}° N</span>
        <span>{(west + step * width).toFixed(4)}° E</span></div>
      <div className="mt-4 grid grid-cols-5 text-center">
        {labels.map((label, i) => <span key={label}>
          <span className="mb-1 block h-2" style={{ background: shades[i] }} />{label}
        </span>)}
      </div>
      <p aria-live="polite" className="my-3 rounded-lg bg-slate-100 p-3">
        <strong className="block text-sm">{labels[value - 1]} · {value}/5</strong>
        Cell centre · {(north - (row + .5) * step).toFixed(4)}° N, {(west + (col + .5) * step).toFixed(4)}° E
      </p>
    </div>
    <p className="text-sm text-slate-600">Select a cell or use arrow keys. The teal dot marks the weather request.
      Ranks describe relative susceptibility. They give no timing or probability of a landslide.</p>
    <p className="mt-3 text-xs text-teal-800">
      <a className="underline" href="https://doi.org/10.1007/s11069-017-2757-y">Stanley &amp; Kirschbaum (2017)</a>
      {" · "}<a className="underline" href={grid.url}>NASA raster (TIFF)</a>
    </p>
  </section>;
}
