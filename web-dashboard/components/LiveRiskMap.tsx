"use client";

import { useEffect, useRef, useState } from "react";
import type { Map as LibreMap, GeoJSONSource } from "maplibre-gl";
import type { Feature, FeatureCollection, Polygon } from "geojson";
import { getApi, type Zone } from "@/lib/sentinel-api";

function features(zones: Zone[]): FeatureCollection<Polygon> {
  return {
    type: "FeatureCollection",
    features: zones.filter(z => z.polygon?.length >= 3).map<Feature<Polygon>>(z => {
      const ring = z.polygon.map(p => [p.lng, p.lat]);
      ring.push([...ring[0]]);
      return {
        type: "Feature", properties: { id: z.zone_id, priority: z.operational_priority },
        geometry: { type: "Polygon", coordinates: [ring] }
      };
    })
  };
}

export default function LiveRiskMap() {
  const container = useRef<HTMLDivElement>(null);
  const map = useRef<LibreMap | null>(null);
  const latest = useRef<Zone[]>([]);
  const [zones, setZones] = useState<Zone[]>([]);
  const [status, setStatus] = useState("Connecting");
  const [updated, setUpdated] = useState<Date | null>(null);
  const [mapError, setMapError] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    let busy = false;
    async function poll() {
      if (busy) return;
      busy = true;
      try {
        const data = await getApi<Zone[]>("/api/v1/zones", controller.signal);
        if (!Array.isArray(data)) throw new Error("Invalid zone response");
        if (controller.signal.aborted) return;
        latest.current = data;
        setZones(data);
        setUpdated(new Date());
        setStatus("Connected");
        const source = map.current?.getSource("zones") as GeoJSONSource | undefined;
        source?.setData(features(data));
      } catch {
        if (!controller.signal.aborted) setStatus("Disconnected · data may be stale");
      } finally { busy = false; }
    }
    void poll();
    const timer = setInterval(poll, 15000);
    return () => { controller.abort(); clearInterval(timer); };
  }, []);

  useEffect(() => {
    let disposed = false;
    let instance: LibreMap | null = null;
    void import("maplibre-gl").then(lib => {
      if (disposed || !container.current) return;
      instance = new lib.Map({
        container: container.current, center: [88.6138, 27.3314], zoom: 12,
        pitch: 45,
        style: {
          version: 8,
          sources: {
            imagery: { type: "raster", tiles: ["https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"], tileSize: 256, attribution: "Esri World Imagery" },
            elevation: { type: "raster-dem", tiles: ["https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"], encoding: "terrarium", tileSize: 256 }
          },
          layers: [{ id: "imagery", type: "raster", source: "imagery" }],
          terrain: { source: "elevation", exaggeration: 1 }
        }
      });
      map.current = instance;
      instance.addControl(new lib.NavigationControl());
      instance.on("load", () => {
        if (!instance || disposed) return;
        instance.addSource("zones", { type: "geojson", data: features(latest.current) });
        instance.addLayer({
          id: "zone-fill", type: "fill", source: "zones",
          paint: { "fill-opacity": 0.45, "fill-color": [
            "match", ["get", "priority"], "CRITICAL", "#dc2626", "HIGH", "#f97316",
            "MEDIUM", "#eab308", "#16a34a"
          ] }
        });
        instance.addLayer({ id: "zone-border", type: "line", source: "zones", paint: { "line-color": "#ffffff", "line-width": 2 } });
      });
    }).catch(() => { if (!disposed) setMapError(true); });
    return () => { disposed = true; instance?.remove(); map.current = null; };
  }, []);

  return <section className="rounded-2xl bg-white p-4 shadow-sm space-y-3">
    <h2 className="text-xl font-bold">Risk map</h2>
    <p role="status">{status} · Last received {updated ? updated.toLocaleString() : "never"}</p>
    <p className="text-sm text-amber-800">Illustrative zones and heuristic scores. No validated forecast or live rainfall feed is connected.</p>
    <div ref={container} className="h-96 rounded-xl overflow-hidden" />
    {mapError && <p>Map could not be initialized.</p>}
    <div className="flex flex-wrap gap-3">
      {zones.map(z => <div key={z.zone_id} className="rounded border p-2">
        <strong>{z.zone_id}</strong> · {z.operational_priority} · {z.hazard_risk}/100
      </div>)}
    </div>
  </section>;
}
