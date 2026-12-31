"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { applyUser, completeSignin } from "@/lib/oidc";

export default function AuthCallbackPage() {
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let active = true;
    Promise.resolve().then(completeSignin).then(user => {
        if (!active) return;
        if (user.expired || !user.access_token) { setFailed(true); return; }
        applyUser(user);
        window.location.replace("/");
      }).catch(() => {
        if (active) {
          window.history.replaceState(null, "", "/auth/callback");
          setFailed(true);
        }
      });
    return () => { active = false; };
  }, []);
  return <section className="panel p-6">
    {failed ? <><h1>Sign-in failed</h1><p>Check the identity provider configuration and try again.</p>
      <Link href="/settings" className="btn">Connection settings</Link></>
      : <p role="status">Completing sign-in…</p>}
  </section>;
}
