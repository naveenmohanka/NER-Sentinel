"use client";

import { useState } from "react";
import Link from "next/link";

export default function HelpChatWidget() {
  const [open, setOpen] = useState(false);
  return <div className="fixed bottom-6 right-6 z-50">
    {open && <section className="mb-3 rounded-xl bg-white border shadow-lg p-4 space-y-2">
      <h2 className="font-bold">Navigation help</h2>
      <p className="text-sm">Choose a page to continue.</p>
      {[
        ["/", "Risk map and field reports"],
        ["/report-hazard", "Submit a field report"],
        ["/alerts-status", "View alert prototype"],
        ["/settings", "Configure API session"]
      ].map(([href, label]) => <Link key={href} href={href}
        className="block underline" onClick={() => setOpen(false)}>{label}</Link>)}
    </section>}
    <button className="bg-slate-800 text-white px-4 py-2 rounded-lg shadow" type="button"
      onClick={() => setOpen(!open)}>{open ? "Close help" : "Help"}</button>
  </div>;
}
