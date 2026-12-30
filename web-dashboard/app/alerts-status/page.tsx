"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import { apiBase, apiHeaders } from "@/lib/sentinel-api";

type Alert = {
  id: string; zone: string; status: string; version: number; createdAt: number; expiresAt: number;
  acknowledgements: number; reportId: string; messages: Record<string, string>;
};
type Event = { revision: number; status: string; actor: string; reason: string; event_at: number };

export default function AlertsPage() {
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [selected, select] = useState<string | null>(null);
  const [history, setHistory] = useState<Event[]>([]);
  const [reason, setReason] = useState("");
  const [language, setLanguage] = useState("en");
  const [notice, setNotice] = useState("");
  const [attempt, refresh] = useState(0);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    let disposed = false;
    async function load() {
      try {
        const response = await fetch(apiBase + "/api/v1/alerts", {
          headers: apiHeaders(), cache: "no-store",
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(12000)])
        });
        if (!response.ok) throw Error(response.status === 401 || response.status === 403
          ? "Officer access required. Set a token with alerts.manage in Settings." : "Alert queue unavailable.");
        const rows: Alert[] = await response.json();
        if (!Array.isArray(rows)) throw Error("Invalid alert queue.");
        if (!disposed) setAlerts(rows);
      } catch (e) {
        if (!disposed) { setAlerts([]); select(null); setNotice(e instanceof Error ? e.message : "Queue unavailable."); }
      }
    }
    void load();
    const timer = setInterval(() => void load(), 15000);
    return () => { disposed = true; controller.abort(); clearInterval(timer); };
  }, [attempt]);
  useEffect(() => {
    if (!selected) return;
    const controller = new AbortController();
    void fetch(apiBase + "/api/v1/alerts/" + selected + "/history", {
      headers: apiHeaders(), cache: "no-store", signal: controller.signal
    }).then(r => { if (!r.ok) throw Error(); return r.json(); })
      .then((rows: Event[]) => { if (!controller.signal.aborted) setHistory(rows); })
      .catch(() => { if (!controller.signal.aborted) setNotice("History unavailable."); });
    return () => controller.abort();
  }, [selected, attempt]);

  async function act(alert: Alert, action: "APPROVE" | "CANCEL") {
    if (!reason.trim() || busy) return;
    setBusy(true);
    try {
      const r = await fetch(apiBase + "/api/v1/alerts/" + alert.id + "/actions", {
        method: "POST", headers: { ...apiHeaders(), "Content-Type": "application/json" },
        signal: AbortSignal.timeout(12000),
        body: JSON.stringify({ action, reason: reason.trim(), version: alert.version })
      });
      if (!r.ok) throw Error(r.status === 409 ? "Alert changed or expired. Review the latest history."
        : "Action failed. Check your access and refresh.");
      setNotice(action === "APPROVE" ? "Approved for the app inbox." : "Alert cancelled.");
      setReason(""); setHistory([]); refresh(n => n + 1);
    } catch (e) { setNotice(e instanceof Error ? e.message : "Check the alert history before retrying."); refresh(n => n + 1); }
    finally { setBusy(false); }
  }

  return <div className="flex min-h-screen">
    <div className="hidden md:block"><Sidebar /></div>
    <div className="min-w-0 flex-1"><TopNavbar title="Alerts & Status" />
      <main className="mx-auto max-w-4xl space-y-4 p-4 md:p-8">
        <h1 className="text-3xl font-bold">Officer alert review</h1>
        <p className="text-sm text-slate-700">Verified field reports in the pilot zones create candidates.
          Approval publishes a six-hour in-app notice. Check the source report before acting.</p>
        <div className="flex flex-wrap gap-4 text-sm font-semibold text-teal-800">
          <Link href="/" className="underline">Field reports</Link>
          <Link href="/settings" className="underline">Settings</Link>
          <button className="underline" onClick={() => refresh(n => n + 1)}>Refresh</button>
        </div>
        {notice && <p role="status" className="rounded-lg bg-amber-100 p-3">{notice}</p>}
        {!alerts.length && <p>No alerts loaded.</p>}
        {alerts.map(a => <article key={a.id} className="space-y-3 rounded-xl bg-white p-5 shadow-sm">
          <h2 className="font-bold">{a.zone} · {a.status}</h2>
          <p className="text-xs text-slate-600">Created {new Date(a.createdAt).toLocaleString()} ·
            Expires {new Date(a.expiresAt).toLocaleString()} · Acknowledged {a.acknowledgements}</p>
          <p className="text-xs text-slate-600">Source report {a.reportId}</p>
          <Link href="/#reports" className="text-sm text-teal-800 underline">Inspect field reports</Link>
          <label className="text-sm">Message language{" "}
            <select className="rounded border p-1" value={language} onChange={e => setLanguage(e.target.value)}>
              <option value="en">English</option><option value="hi">Hindi</option><option value="ne">Nepali</option>
            </select>
          </label>
          <p>{a.messages[language]}</p>
          <button className="text-teal-800 underline" onClick={() => {
            select(selected === a.id ? null : a.id); setHistory([]); setReason("");
          }}>{selected === a.id ? "Close review" : "Review history and actions"}</button>
          {selected === a.id && <div className="space-y-3 border-t pt-3">
            <ol>{history.map(e => <li key={e.revision} className="my-2 text-sm">
              {e.status} · {e.actor} · {new Date(e.event_at).toLocaleString()}<p>{e.reason}</p>
            </li>)}</ol>
            {["PENDING", "APPROVED"].includes(a.status) && <>
              <label className="block text-sm">Reason
                <textarea className="block w-full rounded border p-2" maxLength={500}
                  value={reason} onChange={e => setReason(e.target.value)} />
              </label>
              {a.status === "PENDING" && <button disabled={!reason.trim() || busy}
                className="rounded bg-teal-800 px-3 py-2 text-white disabled:opacity-50"
                onClick={() => void act(a, "APPROVE")}>Approve in-app notice</button>}
              <button disabled={!reason.trim() || busy} className="ml-2 rounded border px-3 py-2 disabled:opacity-50"
                onClick={() => void act(a, "CANCEL")}>Cancel alert</button>
            </>}
          </div>}
        </article>)}
      </main>
    </div>
  </div>;
}
