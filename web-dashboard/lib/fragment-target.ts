"use client";

import { useSyncExternalStore } from "react";

function subscribe(callback: () => void) {
  window.addEventListener("hashchange", callback);
  window.addEventListener("popstate", callback);
  return () => {
    window.removeEventListener("hashchange", callback);
    window.removeEventListener("popstate", callback);
  };
}
const snapshot = () => window.location.hash;
const serverSnapshot = () => "";

export function useFragmentTarget(prefix: string) {
  const hash = useSyncExternalStore(subscribe, snapshot, serverSnapshot);
  const start = "#" + prefix + "-";
  if (!hash.startsWith(start)) return null;
  try {
    const id = decodeURIComponent(hash.slice(start.length));
    return id && id.length <= 256 ? id : null;
  } catch { return null; }
}

export function targetHref(path: string, prefix: string, id: string) {
  return path + "#" + prefix + "-" + encodeURIComponent(id);
}
