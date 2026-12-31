"use client";

import { useEffect, useState, type ReactNode } from "react";
import { applyUser, getOidcManager, oidcConfigured } from "@/lib/oidc";

export default function AuthBoundary({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(!oidcConfigured);
  useEffect(() => {
    if (!oidcConfigured) return;
    let active = true;
    let cleanup = () => {};
    try {
      const manager = getOidcManager();
      const loaded = (user: Parameters<typeof applyUser>[0]) => applyUser(user);
      const cleared = () => applyUser(null);
      manager.events.addUserLoaded(loaded);
      manager.events.addUserUnloaded(cleared);
      manager.events.addAccessTokenExpired(cleared);
      cleanup = () => {
        manager.events.removeUserLoaded(loaded);
        manager.events.removeUserUnloaded(cleared);
        manager.events.removeAccessTokenExpired(cleared);
      };
      manager.getUser().then(user => { if (active) applyUser(user); })
        .catch(() => { if (active) applyUser(null); })
        .finally(() => { if (active) setReady(true); });
    } catch {
      applyUser(null);
      queueMicrotask(() => { if (active) setReady(true); });
    }
    return () => { active = false; cleanup(); };
  }, []);
  return ready ? children : <p role="status" className="p-6">Loading session…</p>;
}
