"use client";

import { useEffect, useState } from "react";
import { getOidcManager, oidcConfigured } from "@/lib/oidc";
import { setAccessToken } from "@/lib/sentinel-api";

export default function OidcControls() {
  const [signedIn, setSignedIn] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!oidcConfigured) return;
    let active = true;
    try {
      const manager = getOidcManager();
      const loaded = () => setSignedIn(true);
      const cleared = () => setSignedIn(false);
      manager.events.addUserLoaded(loaded);
      manager.events.addUserUnloaded(cleared);
      manager.events.addAccessTokenExpired(cleared);
      manager.getUser().then(user => { if (active) setSignedIn(Boolean(user && !user.expired)); })
        .catch(() => { if (active) setError("Unable to restore the session."); });
      return () => {
        active = false;
        manager.events.removeUserLoaded(loaded);
        manager.events.removeUserUnloaded(cleared);
        manager.events.removeAccessTokenExpired(cleared);
      };
    } catch { queueMicrotask(() => { if (active) setError("Identity provider configuration is invalid."); }); }
  }, []);
  async function signIn() {
    setBusy(true); setError("");
    try { await getOidcManager().signinRedirect(); }
    catch { setError("Could not start sign-in. Check the identity provider configuration."); setBusy(false); }
  }
  async function endSession() {
    setBusy(true); setError("");
    try {
      await getOidcManager().removeUser();
      setAccessToken("");
      // Reload to clear data held by dashboard components.
      window.location.replace("/settings");
    } catch { setError("Could not end the local session."); setBusy(false); }
  }
  return <div className="space-y-3">
    <p role="status">{signedIn ? "Signed in for this browser session" : "Not signed in"}</p>
    {signedIn ? <button className="btn" disabled={busy} onClick={endSession}>End local session</button>
      : <button className="btn btn-primary" disabled={busy} onClick={signIn}>Sign in</button>}
    {error && <p role="alert">{error}</p>}
  </div>;
}
