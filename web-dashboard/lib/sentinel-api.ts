export interface Zone {
  zone_id: string;
  center: { lat: number; lng: number };
  polygon: { lat: number; lng: number }[];
  hazard_risk: number | null;
  assessment_mode: string;
  experimental_probability: number | null;
  model_version: string | null;
  baseline_susceptibility: number | null;
  susceptibility_scale: string;
  susceptibility_source: string;
  environment: {
    source: string; status: string; retrieved_at: number | null; valid_hour: number | null;
    liquid_24h_mm: number | null; liquid_72h_mm: number | null;
    forecast_liquid_24h_mm: number | null; elevation_m: number | null;
  };
  operational_priority: string;
  community_reports: number;
  reasoning: string[];
}

export type ReviewStatus = "PENDING" | "VERIFIED" | "REJECTED";

export interface Decision {
  revision: number;
  status: ReviewStatus;
  reason: string;
  reviewer: string;
  reviewed_at: number;
}

export interface FieldReport {
  review_status: ReviewStatus;
  review_version: number;
  report_id: string;
  client_report_id: string;
  lat: number;
  lng: number;
  report_type: string;
  timestamp: number;
  zone_id: string | null;
  image_url: string | null;
}

export const apiBase = (process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080").replace(/\/$/, "");

let accessToken = "";
export function setAccessToken(value: string) { accessToken = value.trim(); }
export function hasAccessToken() { return accessToken.length > 0; }
export function apiHeaders(): Record<string, string> {
  return accessToken ? { Authorization: "Bearer " + accessToken } : {};
}

export async function getApi<T>(path: string, signal: AbortSignal): Promise<T> {
  const response = await fetch(apiBase + path, { signal, cache: "no-store", headers: apiHeaders() });
  if (!response.ok) throw new Error("API returned HTTP " + response.status);
  return response.json() as Promise<T>;
}
