"use client";

import { useEffect, useRef, useState } from "react";
import type { Map as LibreMap, Marker, GeoJSONSource, StyleSpecification } from "maplibre-gl";
import type { FeatureCollection, Point, Polygon, LineString } from "geojson";
import { getApi, type FieldReport, type Zone } from "@/lib/sentinel-api";
import type { Network } from "@/app/roads/graph";
import type { Feed } from "@/lib/command-feed";
import { FeedIndicator, StatusPill } from "./CommandUI";
import { Icon } from "./Sidebar";
import { attachOutline } from "./MapOutline";

const CENTRE: [number, number] = [88.6138, 27.3314];
const zoneFeatures = (zones: Zone[]): FeatureCollection<Polygon> => ({
  type: "FeatureCollection", features: zones.map(z => {
    const ring = z.polygon.map(p => [p.lng, p.lat]);
    if (ring.length && (ring[0][0] !== ring.at(-1)?.[0] || ring[0][1] !== ring.at(-1)?.[1])) ring.push([...ring[0]]);
    return { type: "Feature", properties: { id: z.zone_id },
      geometry: { type: "Polygon", coordinates: [ring] } };
  })
});
const reportFeatures = (reports: FieldReport[]): FeatureCollection<Point> => ({
  type: "FeatureCollection", features: reports.map(r => ({
    type: "Feature", properties: { id: r.report_id, status: r.review_status },
    geometry: { type: "Point", coordinates: [r.lng, r.lat] }
  }))
});
const emptyRoads: FeatureCollection<LineString> = { type: "FeatureCollection", features: [] };
function roadFeatures(network: Network): FeatureCollection<LineString> {
  if (!Array.isArray(network.edges)) throw Error("Invalid road network");
  return { type: "FeatureCollection", features: network.edges.filter(edge =>
    Array.isArray(edge.line) && edge.line.length >= 2 && edge.line.every(p =>
      Array.isArray(p) && p.length === 2 && Number.isFinite(p[0]) && Number.isFinite(p[1])
        && Math.abs(p[0]) <= 180 && Math.abs(p[1]) <= 90
    )).map(edge => ({ type: "Feature", properties: {}, geometry: { type: "LineString", coordinates: edge.line } })) };
}
function style(zones: Zone[], reports: FieldReport[]): StyleSpecification {
  return { version: 8, sources: {
    imagery: { type: "raster", tiles: ["https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"],
      tileSize: 256, attribution: "Esri World Imagery", maxzoom: 19 },
    elevation: { type: "raster-dem", tiles: ["https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"],
      encoding: "terrarium", tileSize: 256, maxzoom: 15, attribution: "Terrain Tiles" },
    roads: { type: "geojson", data: emptyRoads, attribution: "© OpenStreetMap contributors (pilot road graph)" },
    zones: { type: "geojson", data: zoneFeatures(zones) },
    reports: { type: "geojson", data: reportFeatures(reports) }
  }, layers: [
    { id: "base", type: "background", paint: { "background-color": "#19343e" } },
    { id: "imagery", type: "raster", source: "imagery", layout: { visibility: "none" }, paint: { "raster-brightness-max": .82, "raster-saturation": -.15 } },
    { id: "road-lines", type: "line", source: "roads", paint: { "line-color": "#77949f", "line-opacity": .72, "line-width": ["interpolate", ["linear"], ["zoom"], 11, .7, 15, 2.2] } },
    { id: "zone-fill", type: "fill", source: "zones", paint: { "fill-color": "#8dc5d5", "fill-opacity": .23 } },
    { id: "zone-border", type: "line", source: "zones", paint: { "line-color": "#baf0f6", "line-width": 2.4, "line-dasharray": [3, 2] } },
    { id: "report-dots", type: "circle", source: "reports", paint: {
      "circle-radius": 7, "circle-color": ["match", ["get", "status"], "PENDING", "#f05a50", "VERIFIED", "#65e3b6", "#a8b6bb"],
      "circle-stroke-color": "#132b33", "circle-stroke-width": 2
    } }
  ] };
}
export type MapFocus = { lat: number; lng: number; name: string; key: string; status?: string };
type Props = { publicView?: boolean; zones: Feed<Zone>; reports: Feed<FieldReport>; focus: MapFocus | null; selectReport: (id: string) => void; clearFocus: () => void };

export default function LiveRiskMap({ zones, reports, focus, selectReport, clearFocus, publicView = false }: Props) {
  const container = useRef<HTMLDivElement>(null);
  const map = useRef<LibreMap | null>(null);
  const latest = useRef({ zones: zones.data, reports: reports.data, selectReport });
  const roadData = useRef(emptyRoads);
  const satelliteMode = useRef(false);
  const [ready, setReady] = useState(false);
  const [failed, setFailed] = useState(false);
  const [tileWarning, setTileWarning] = useState(false);
  const [satellite, setSatellite] = useState(false);
  const [roadStatus, setRoadStatus] = useState<"loading" | "ready" | "error">("loading");
  const [terrain, setTerrain] = useState(false);

  useEffect(() => {
    latest.current = { zones: zones.data, reports: reports.data, selectReport };
    const instance = map.current;
    if (!ready || !instance) return;
    (instance.getSource("zones") as GeoJSONSource | undefined)?.setData(zoneFeatures(zones.data));
    (instance.getSource("reports") as GeoJSONSource | undefined)?.setData(reportFeatures(reports.data));
    instance.triggerRepaint();
  }, [zones.data, reports.data, selectReport, ready]);

  useEffect(() => {
    let disposed = false;
    let instance: LibreMap | null = null;
    let observer: ResizeObserver | null = null;
    let detachOutline = () => {};
    void import("maplibre-gl").then(lib => {
      if (disposed || !container.current) return;
      instance = new lib.Map({ container: container.current, center: CENTRE, zoom: 12.5,
        pitch: 0, style: style(latest.current.zones, latest.current.reports),
        attributionControl: { compact: true } });
      map.current = instance;
      instance.addControl(new lib.NavigationControl({ visualizePitch: true }), "top-right");
      instance.addControl(new lib.ScaleControl({ unit: "metric" }), "bottom-left");
      observer = new ResizeObserver(() => instance?.resize());
      observer.observe(container.current);
      instance.once("style.load", () => {
        if (disposed || !instance) return;
        (instance.getSource("zones") as GeoJSONSource).setData(zoneFeatures(latest.current.zones));
        (instance.getSource("reports") as GeoJSONSource).setData(reportFeatures(latest.current.reports));
        detachOutline = attachOutline(instance, () => ({ ...latest.current, roads: roadData.current, satellite: satelliteMode.current }));
        instance.on("click", event => {
          if (!instance) return;
          const nearest = latest.current.reports.map(r => {
            const p = instance!.project([r.lng, r.lat]);
            return { id: r.report_id, distance: Math.hypot(p.x - event.point.x, p.y - event.point.y) };
          }).sort((a, b) => a.distance - b.distance)[0];
          if (nearest && nearest.distance <= 12) latest.current.selectReport(nearest.id);
        });
        instance.on("mousemove", event => {
          if (!instance) return;
          const nearby = latest.current.reports.some(r => {
            const p = instance!.project([r.lng, r.lat]);
            return Math.hypot(p.x - event.point.x, p.y - event.point.y) <= 12;
          });
          instance.getCanvas().style.cursor = nearby ? "pointer" : "";
        });
        setReady(true);
      });
      instance.on("error", () => { if (!disposed) setTileWarning(true); });
    }).catch(() => { if (!disposed) setFailed(true); });
    return () => { disposed = true; observer?.disconnect(); detachOutline(); instance?.remove(); map.current = null; };
  }, []);

  useEffect(() => {
    if (!ready || !map.current) return;
    const controller = new AbortController();
    void getApi<Network>("/api/v1/roads/network", AbortSignal.any([controller.signal, AbortSignal.timeout(12000)]))
      .then(network => {
        if (!controller.signal.aborted && map.current) {
          roadData.current = roadFeatures(network);
          (map.current.getSource("roads") as GeoJSONSource).setData(roadData.current);
          map.current.triggerRepaint();
          setRoadStatus("ready");
        }
      }).catch(() => { if (!controller.signal.aborted) setRoadStatus("error"); });
    return () => controller.abort();
  }, [ready]);

  useEffect(() => {
    if (!ready || !map.current) return;
    let active = true;
    const markers: Marker[] = [];
    void import("maplibre-gl").then(lib => {
      if (!active || !map.current) return;
      for (const zone of zones.data) {
        const label = document.createElement("span");
        label.className = "map-zone-label";
        label.textContent = zone.zone_id;
        markers.push(new lib.Marker({ element: label, anchor: "bottom", offset: [0, -12] })
          .setLngLat([zone.center.lng, zone.center.lat]).addTo(map.current));
      }
    }).catch(() => {});
    return () => { active = false; markers.forEach(marker => marker.remove()); };
  }, [zones.data, ready]);

  useEffect(() => {
    const instance = map.current;
    if (!ready || !instance) return;
    satelliteMode.current = satellite;
    for (const layer of ["imagery", "road-lines", "zone-fill", "zone-border", "report-dots"]) {
      instance.setLayoutProperty(layer, "visibility", satellite ? "visible" : "none");
    }
    instance.triggerRepaint();
    instance.setTerrain(terrain && satellite ? { source: "elevation", exaggeration: 1 } : null);
    instance.setPitch(terrain && satellite ? 45 : 0);
  }, [ready, satellite, terrain]);

  const focusKey = focus?.key;
  const lat = focus?.lat;
  const lng = focus?.lng;
  useEffect(() => {
    if (!focusKey || lat == null || lng == null || !ready || !map.current) return;
    map.current.jumpTo({ center: [lng, lat], zoom: 14 });
  }, [focusKey, lat, lng, ready]);

  function reset() {
    clearFocus();
    map.current?.jumpTo({ center: CENTRE, zoom: 12.5, bearing: 0 });
  }

  return <section className={"panel situation-map " + (publicView ? "public-map" : "")} id="zone-map">
    <div className="panel-header">
      <div><h2>Situation map</h2><p>{publicView ? "Gangtok pilot boundaries and mapped roads" : "Gangtok pilot zones and submitted positions"}</p></div>
      <FeedIndicator status={zones.status} updated={zones.updated} />
    </div>
    <div className="px-4 pb-3 flex items-center flex-wrap gap-2">
      <button type="button" className="map-tool" aria-pressed={satellite} disabled={!ready}
        onClick={() => setSatellite(true)}><Icon name="satellite_alt" className="!text-[16px]" /> Satellite</button>
      <button type="button" className="map-tool" aria-pressed={!satellite} disabled={!ready}
        onClick={() => { setSatellite(false); setTerrain(false); }}><Icon name="map" className="!text-[16px]" /> Outline</button>
      <button type="button" className="map-tool" aria-pressed={terrain} disabled={!ready || !satellite}
        onClick={() => setTerrain(!terrain)}>3D terrain</button>
      <button type="button" className="map-tool ml-auto" disabled={!ready} onClick={reset}>
        <Icon name="my_location" className="!text-[16px]" /> Reset view
      </button>
    </div>
    <div className="map-canvas">
      <div ref={container} className="map-container" aria-label="Interactive pilot zone and report map" />
      {!ready && <div className="absolute inset-0 grid place-items-center bg-[#18353d] text-center text-sm text-teal-50 p-6">
        <div><Icon name={failed ? "map" : "hourglass_top"} className="!text-[32px] mb-3" />
          <p>{failed ? "Map cannot be displayed on this device." : "Loading map…"}</p>
          <p className="mt-2 text-xs text-teal-100">Use the report list to inspect coordinates and review status.</p></div>
      </div>}
    </div>
    <div className="map-dark-panel">
      <span><i className="legend-dot" style={{ background: "#8dc5d5" }} />Pilot boundary</span>
      {roadStatus === "ready" && <span><i className="legend-dot" style={{ background: "#77949f" }} />Mapped roads</span>}
      {!publicView && <span><i className="legend-dot" style={{ background: "#f05a50" }} />Pending review</span>}
      {!publicView && <span><i className="legend-dot" style={{ background: "#65e3b6" }} />Verified</span>}
      {!publicView && <span><i className="legend-dot" style={{ background: "#a8b6bb" }} />Rejected</span>}
    </div>
    {focus && <div className="panel-body panel-rule text-sm">
      <strong className="mr-2">{focus.name}</strong>{focus.status && <StatusPill status={focus.status} />}
      <span className="block mt-1 text-xs text-slate-600">{focus.lat.toFixed(5)}, {focus.lng.toFixed(5)}</span>
      {publicView && <a className="text-link mt-2 inline-block" href="#pilot-zones">Back to pilot zones</a>}
    </div>}
    <div className="map-footer">
      {tileWarning && satellite && <p role="status" className="mb-1 font-semibold text-amber-800">
        Map tiles may be unavailable. Select Outline to see local map data without the basemap.</p>}
      {roadStatus === "error" && <p className="mb-1">Road outline unavailable.</p>}
      {!publicView && reports.status !== "ready" && <p className="mb-1 font-semibold">Report positions unavailable until the report feed connects.</p>}
      Sample boundaries and submitted locations do not establish hazard levels or safe travel. {!publicView && "Map colours represent report review status."}
      {roadStatus === "ready" && <> Road outline: <a className="underline" href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a> · <a className="underline" href="https://opendatacommons.org/licenses/odbl/1-0/">ODbL 1.0</a>.</>}
    </div>
  </section>;
}
