// Draw the actual local pilot geometry without requiring raster tiles or GPU vector rendering.
import type { Map as LibreMap } from "maplibre-gl";
import type { FeatureCollection, LineString } from "geojson";
import type { Zone, FieldReport } from "@/lib/sentinel-api";

export function attachOutline(map: LibreMap, data: () => {
  zones: Zone[]; reports: FieldReport[]; roads: FeatureCollection<LineString>; satellite: boolean;
}) {
  const canvas = document.createElement("canvas");
  canvas.setAttribute("aria-hidden", "true");
  Object.assign(canvas.style, { position: "absolute", inset: "0", width: "100%", height: "100%", pointerEvents: "none" });
  map.getCanvasContainer().append(canvas);
  const context = canvas.getContext("2d");
  if (!context) { canvas.remove(); return () => {}; }

  function draw() {
    if (!context) return;
    const { zones, reports, roads, satellite } = data();
    canvas.style.display = satellite ? "none" : "block";
    if (satellite) return;
    const width = map.getCanvas().clientWidth, height = map.getCanvas().clientHeight;
    const scale = window.devicePixelRatio || 1;
    if (canvas.width !== Math.round(width * scale) || canvas.height !== Math.round(height * scale)) {
      canvas.width = Math.round(width * scale); canvas.height = Math.round(height * scale);
    }
    context.setTransform(scale, 0, 0, scale, 0, 0);
    context.clearRect(0, 0, width, height);
    const path = (coordinates: number[][]) => {
      coordinates.forEach((coordinate, index) => {
        const p = map.project([coordinate[0], coordinate[1]]);
        if (index === 0) context.moveTo(p.x, p.y); else context.lineTo(p.x, p.y);
      });
    };
    context.strokeStyle = "#77949f"; context.globalAlpha = .8;
    context.lineWidth = Math.max(.7, Math.min(2.2, .7 + (map.getZoom() - 11) * .375));
    context.beginPath();
    for (const road of roads.features) path(road.geometry.coordinates);
    context.stroke();
    context.globalAlpha = 1;
    for (const zone of zones) {
      context.beginPath(); path(zone.polygon.map(p => [p.lng, p.lat])); context.closePath();
      context.fillStyle = "rgba(141,197,213,.23)"; context.fill();
      context.strokeStyle = "#baf0f6"; context.lineWidth = 2;
      context.setLineDash([6, 4]); context.stroke(); context.setLineDash([]);
    }
    for (const r of reports) {
      const p = map.project([r.lng, r.lat]);
      context.beginPath(); context.arc(p.x, p.y, 7, 0, Math.PI * 2);
      context.fillStyle = r.review_status === "PENDING" ? "#ffc85e" : r.review_status === "VERIFIED" ? "#65e3b6" : "#a8b6bb";
      context.fill(); context.strokeStyle = "#132b33"; context.lineWidth = 2; context.stroke();
    }
  }

  map.on("render", draw);
  return () => { map.off("render", draw); canvas.remove(); };
}
