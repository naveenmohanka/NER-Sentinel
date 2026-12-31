export type Point = [number, number];
export type Segment = { a: string; b: string; name: string; oneWay: boolean; metres: number; line: Point[] };
export type Network = {
  edges: Segment[]; sourceHash: string; retrieved: string; bbox: number[];
  license: string; attribution: string;
};
export type Route = { metres: number; edges: number[] };
export type Plan = {
  sourceHash: string; checkedAt: number; status: "CANDIDATES" | "NO_ROUTE" | "UNMATCHED_BLOCKAGE";
  radiusMetres: number; pending: number; rerouted: boolean; routes: Route[];
  closures: { report: string; verifiedAt: number; edges: number[] }[];
};

export function buildMap(network: Network) {
  const [west, south, east, north] = network.bbox;
  function project([lng, lat]: Point): Point {
    return [(lng - west) * 111195 * Math.cos((north + south) * Math.PI / 360), (north - lat) * 111195];
  }
  const points = new Map<string, Point>();
  const labels = new Map<string, Set<string>>();
  const lines = network.edges.map(edge => {
    points.set(edge.a, edge.line[0]);
    points.set(edge.b, edge.line[edge.line.length - 1]);
    for (const id of [edge.a, edge.b]) {
      if (!labels.has(id)) labels.set(id, new Set());
      labels.get(id)!.add(edge.name);
    }
    return edge.line.map(project);
  });
  const paths = lines.map(line => "M" + line.map(p => p.map(Math.round).join(",")).join("L"));
  const stops = Array.from(points, ([id, position]) => {
    const names = [...labels.get(id)!];
    const named = names.filter(n => /^[A-Z]/.test(n));
    const name = (named.length ? named : names).sort().join(" / ");
    return { id, position, xy: project(position), name, named: !!named.length,
      label: name + " · " + position[1].toFixed(5) + ", " + position[0].toFixed(5) };
  }).sort((a, b) => Number(b.named) - Number(a.named) || a.label.localeCompare(b.label));
  return { stops, paths, lines, full: [project([west, north]), project([east, south])] };
}
export type MapData = ReturnType<typeof buildMap>;

export function routeNames(network: Network, route: Route) {
  const names = route.edges.map(i => network.edges[i].name);
  return names.filter((s, i) => s !== names[i - 1]).join(" → ");
}
