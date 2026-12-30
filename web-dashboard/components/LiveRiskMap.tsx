"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import type { Map as LibreMap, GeoJSONSource } from "maplibre-gl";
import type { Feature, FeatureCollection, Polygon } from "geojson";
import { getApi, type FieldReport, type Zone } from "@/lib/sentinel-api";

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

export default function LiveRiskMap({ located }: { located?: FieldReport | null }) {
  const container = useRef<HTMLDivElement>(null);
  const map = useRef<LibreMap | null>(null);
  const latest = useRef<Zone[]>([]);
  const [zones, setZones] = useState<Zone[]>([]);
  const [status, setStatus] = useState("Connecting");
  const [updated, setUpdated] = useState<Date | null>(null);
  const [ready, setReady] = useState(false);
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
      setReady(true);
      instance.addControl(new lib.NavigationControl());
      instance.on("load", () => {
        if (!instance || disposed) return;
        instance.addSource("zones", { type: "geojson", data: features(latest.current) });
        instance.addLayer({
          id: "zone-fill", type: "fill", source: "zones",
          paint: { "fill-opacity": 0.45, "fill-color": [
            "match", ["get", "priority"], "CRITICAL", "#dc2626", "HIGH", "#f97316",
            "MEDIUM", "#eab308", "LOW", "#16a34a", "#64748b"
          ] }
        });
        instance.addLayer({ id: "zone-border", type: "line", source: "zones", paint: { "line-color": "#ffffff", "line-width": 2 } });
      });
    }).catch(() => { if (!disposed) setMapError(true); });
    return () => { disposed = true; instance?.remove(); map.current = null; };
  }, []);

  useEffect(() => {
    const instance = map.current;
    if (!located || !ready || !instance) return;
    let disposed = false;
    let marker: import("maplibre-gl").Marker | undefined;
    void import("maplibre-gl").then(lib => {
      if (disposed) return;
      const point: [number, number] = [located.lng, located.lat];
      marker = new lib.Marker({ color: "#0f766e" }).setLngLat(point).addTo(instance);
      instance.jumpTo({ center: point, zoom: 14 });
    }).catch(() => { if (!disposed) setMapError(true); });
    return () => { disposed = true; marker?.remove(); };
  }, [located, ready]);

  return <section className="rounded-2xl bg-white p-4 shadow-sm space-y-3">
    <h2 className="text-xl font-bold">Risk map</h2>
    <p role="status">{status} · Last received {updated ? updated.toLocaleString() : "never"}</p>
    <p className="text-sm text-amber-800">
      Sample zone boundaries. Environmental values are model estimates and forecasts.
      Experimental probabilities require independent validation and do not trigger warnings.
    </p>
    <div id="zone-map" className="scroll-mt-20 flex flex-wrap justify-between gap-2 text-sm">
      <span>{located ? "Reported position · " + located.report_type + " · " + located.lat + ", " + located.lng
        : "Select Locate on map in the report queue to view a reported position."}</span>
      <a href="#reports" className="font-semibold text-teal-800 underline">Review queue ↓</a>
    </div>
    <div ref={container} className="h-96 rounded-xl overflow-hidden" />
    {mapError && <p>Map could not be initialized.</p>}
    <div className="grid gap-3 md:grid-cols-3">
      {zones.map(z => <div key={z.zone_id} className="rounded border p-3 space-y-1">
        <strong>{z.zone_id}</strong> · {z.assessment_mode}
        <p>Static susceptibility at centre · {z.susceptibility_source === "NASA_GSFC_GLOBAL_2017" &&
          z.susceptibility_scale === "CENTRE_PIXEL_ORDINAL_1_TO_5" && z.baseline_susceptibility != null
          ? z.baseline_susceptibility + "/5 (NASA GSFC)" : "Unavailable"}</p>
        <p>Feed status · {z.environment?.status || "UNAVAILABLE"}</p>
        <p>Past 24h · {z.environment?.liquid_24h_mm?.toFixed(1) ?? "—"} mm</p>
        <p>Past 72h · {z.environment?.liquid_72h_mm?.toFixed(1) ?? "—"} mm</p>
        <p>Next 24h forecast · {z.environment?.forecast_liquid_24h_mm?.toFixed(1) ?? "—"} mm</p>
        <p>Elevation · {z.environment?.elevation_m?.toFixed(0) ?? "—"} m</p>
        <p className="text-xs">Retrieved · {z.environment?.retrieved_at
          ? new Date(z.environment.retrieved_at * 1000).toISOString() : "never"}</p>
        <p>Experimental estimate · {z.experimental_probability == null ? "Unavailable"
          : (100 * z.experimental_probability).toFixed(1) + "% · " + z.model_version}</p>
      </div>)}
    </div>
    <Link className="inline-block font-semibold text-teal-800 underline" href="/risk-assessment">
      Explore the Gangtok grid and district records →
    </Link>
    <p className="text-xs">
      Weather by <a className="underline" href="https://open-meteo.com/">Open-Meteo</a>.
      Elevation by <a className="underline" href="https://open-meteo.com/en/docs/elevation-api">Copernicus DEM via Open-Meteo</a>.
      Liquid totals include rain and showers.
    </p>
  </section>;
}
