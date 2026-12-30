"use client";

import { useCallback, useEffect, useState } from "react";
import { apiBase, apiHeaders, type FieldReport, type Zone } from "./sentinel-api";

export type FeedStatus = "loading" | "ready" | "error" | "denied";
export type Feed<T> = {
  data: T[];
  status: FeedStatus;
  updated: Date | null;
  refresh: () => void;
};
export type PilotAlert = {
  id: string; zone: string; status: string; version: number; createdAt: number; expiresAt: number;
  acknowledgements: number; reportId: string; messages: Record<string, string>;
};

const point = (p: { lat: number; lng: number }) =>
  p && Number.isFinite(p.lat) && Number.isFinite(p.lng) && Math.abs(p.lat) <= 90 && Math.abs(p.lng) <= 180;
function reportsValid(rows: unknown): rows is FieldReport[] {
  return Array.isArray(rows) && rows.every(r => r && typeof r.report_id === "string" &&
    typeof r.report_type === "string" && Number.isFinite(r.timestamp) && point(r) &&
    ["PENDING", "VERIFIED", "REJECTED"].includes(r.review_status) && Number.isInteger(r.review_version));
}
function zonesValid(rows: unknown): rows is Zone[] {
  return Array.isArray(rows) && rows.every(z => z && typeof z.zone_id === "string" &&
    point(z.center) && Array.isArray(z.polygon) && z.polygon.length >= 3 && z.polygon.every(point));
}
function alertsValid(rows: unknown): rows is PilotAlert[] {
  return Array.isArray(rows) && rows.every(r => r && typeof r.id === "string" &&
    typeof r.zone === "string" && typeof r.status === "string" && Number.isInteger(r.version) &&
    Number.isFinite(r.createdAt) && Number.isFinite(r.expiresAt) &&
    r.messages && typeof r.messages.en === "string");
}

/** No stale reports or false zero counts after an access/network failure. */
function useFeed<T>(path: string, validate: (value: unknown) => value is T[]): Feed<T> {
  const [snapshot, setSnapshot] = useState<Omit<Feed<T>, "refresh">>({
    data: [], status: "loading", updated: null
  });
  const [attempt, retry] = useState(0);
  const refresh = useCallback(() => retry(n => n + 1), []);
  useEffect(() => {
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout>;
    async function poll() {
      try {
        const response = await fetch(apiBase + path, { headers: apiHeaders(), cache: "no-store",
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(12000)]) });
        if (response.status === 401 || response.status === 403) {
          if (!controller.signal.aborted) setSnapshot({ data: [], status: "denied", updated: null });
          return;
        }
        if (!response.ok) throw Error("Request unavailable");
        const rows: unknown = await response.json();
        if (!validate(rows)) throw Error("Invalid response");
        if (!controller.signal.aborted) setSnapshot({ data: rows, status: "ready", updated: new Date() });
      } catch {
        if (!controller.signal.aborted) setSnapshot({ data: [], status: "error", updated: null });
      } finally {
        if (!controller.signal.aborted) timer = setTimeout(poll, 15000);
      }
    }
    void poll();
    return () => { controller.abort(); clearTimeout(timer); };
  }, [path, validate, attempt]);
  return { ...snapshot, refresh };
}

export const useReports = () => useFeed("/api/v1/reports", reportsValid);
export const useZones = () => useFeed("/api/v1/zones", zonesValid);
export const useAlerts = () => useFeed("/api/v1/alerts", alertsValid);

export function reportLabel(value: string) {
  const words = value.toLowerCase().replace(/[_-]+/g, " ").trim();
  return words ? words.charAt(0).toUpperCase() + words.slice(1) : "Incident report";
}
export function reportIcon(value: string) {
  const type = value.toLowerCase();
  if (type.includes("landslide")) return "landslide";
  if (type.includes("road")) return "traffic";
  if (type.includes("flood")) return "water";
  if (type.includes("crack")) return "warning";
  return "report_problem";
}
export function reportCount(feed: Feed<FieldReport>, status?: FieldReport["review_status"]) {
  return feed.status === "ready" ? feed.data.filter(item => !status || item.review_status === status).length : "—";
}
export function timeLabel(timestamp: number) {
  return new Intl.DateTimeFormat("en-IN", { dateStyle: "medium", timeStyle: "short", timeZone: "Asia/Kolkata" })
    .format(new Date(timestamp)) + " IST";
}
