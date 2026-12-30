"use client";

import { useState } from "react";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import { apiBase, hasAccessToken, setAccessToken } from "@/lib/sentinel-api";

export default function SettingsPage() {
  const [token, setToken] = useState("");
  const [status, setStatus] = useState(hasAccessToken() ? "Token set for this session" : "No token set");
  return <div className="flex min-h-screen bg-[#f6f3f5]">
    <Sidebar />
    <div className="flex-1 min-w-0">
      <TopNavbar title="Connection settings" />
      <main className="p-6 space-y-4">
        <h2 className="text-2xl font-bold">API connection</h2>
        <p>API origin: {apiBase}</p>
        <p>Set a short-lived access token from your configured identity provider. It remains in memory until reload.</p>
        <form className="space-y-3" onSubmit={e => {
          e.preventDefault(); setAccessToken(token); setToken("");
          setStatus(hasAccessToken() ? "Token set for this session" : "No token set");
        }}>
          <label className="block">Access token
            <input type="password" autoComplete="off" value={token}
              onChange={e => setToken(e.target.value)} className="block border rounded p-2 w-full max-w-lg" />
          </label>
          <button className="bg-slate-800 text-white rounded px-4 py-2">Set token</button>
          <button type="button" className="border rounded px-4 py-2 ml-2"
            onClick={() => { setAccessToken(""); setToken(""); setStatus("No token set"); }}>Clear token</button>
        </form>
        <p role="status">{status}</p>
      </main>
    </div>
  </div>;
}
