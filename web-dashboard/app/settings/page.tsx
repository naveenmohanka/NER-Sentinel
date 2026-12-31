"use client";

import { useState } from "react";
import { apiBase, hasAccessToken, setAccessToken } from "@/lib/sentinel-api";
import { PageHeading } from "@/components/CommandUI";
import { Icon } from "@/components/Sidebar";
import { oidcConfigured } from "@/lib/oidc";
import OidcControls from "@/components/OidcControls";

export default function SettingsPage() {
  const [token, setToken] = useState("");
  const [status, setStatus] = useState(hasAccessToken() ? "Token set for this session" : "No token set");
  return <>
    <PageHeading title="Connection settings" description="Inspect the configured API endpoint and authorize this browser session." />
    <div className="grid gap-5 xl:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)]">
      <section className="panel">
        <div className="panel-header"><h2>API connection</h2><Icon name="lan" className="text-slate-500" /></div>
        <div className="panel-body panel-rule space-y-4">
          <div><p className="field-label">API origin</p><p className="mt-2 rounded-lg bg-slate-50 p-3 font-mono text-sm wrap-anywhere">{apiBase}</p></div>
          {oidcConfigured ? <OidcControls /> : <form className="space-y-4" onSubmit={e => {
            e.preventDefault(); setAccessToken(token); setToken("");
            setStatus(hasAccessToken() ? "Token set for this session" : "No token set");
          }}>
            <label className="field-label">Access token
              <input type="password" autoComplete="off" value={token} placeholder="Short-lived identity provider token"
                onChange={e => setToken(e.target.value)} className="form-control" />
            </label>
            <p className="text-xs text-slate-600">The token stays in browser memory until the page is reloaded. Never enter a password or server secret.</p>
            <div className="flex gap-2 flex-wrap">
              <button className="btn btn-primary" disabled={!token.trim()}>Set token</button>
              <button type="button" className="btn"
                onClick={() => { setAccessToken(""); setToken(""); setStatus("No token set"); }}>Clear token</button>
            </div>
          </form>}
          {!oidcConfigured && <p role="status" className="rounded-lg bg-slate-100 p-3 text-sm">{status}</p>}
        </div>
      </section>
      <section className="panel">
        <div className="panel-header"><h2>Access requirements</h2></div>
        <div className="panel-body panel-rule space-y-3 text-sm text-slate-600">
          <p>Production API access depends on the scopes granted by the configured identity provider.</p>
          <dl className="space-y-2 text-xs">
            <div><dt className="font-bold">reports.read / reports.review</dt><dd>Read and review field reports.</dd></div>
            <div><dt className="font-bold">reports.write</dt><dd>Submit field reports.</dd></div>
            <div><dt className="font-bold">alerts.manage</dt><dd>Review and manage pilot notices.</dd></div>
          </dl>
          <p className="notice">A local dev server may not require a token. This does not imply production access.</p>
        </div>
      </section>
    </div>
  </>;
}
