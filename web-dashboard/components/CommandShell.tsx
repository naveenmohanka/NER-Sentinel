"use client";

import { useState, useEffect, type ReactNode } from "react";
import { usePathname } from "next/navigation";
import Link from "next/link";
import Sidebar, { Icon, navigation } from "./Sidebar";

export default function CommandShell({ children }: { children: ReactNode }) {
  const path = usePathname();
  const [open, setOpen] = useState(false);
  const current = navigation.find(item => item.href === path);
  useEffect(() => {
    const escape = (event: KeyboardEvent) => { if (event.key === "Escape") setOpen(false); };
    window.addEventListener("keydown", escape);
    return () => window.removeEventListener("keydown", escape);
  }, []);
  return <div className="command-shell">
    <a className="skip-link" href="#main-content">Skip to content</a>
    <Sidebar mobileOpen={open} close={() => setOpen(false)} />
    {open && <button className="nav-backdrop" onClick={() => setOpen(false)} aria-label="Close navigation" />}
    <div className="command-body">
      <header className="command-header">
        <div className="header-title">
          <button type="button" className="mobile-toggle icon-button" aria-label="Toggle navigation"
            aria-expanded={open} aria-controls="command-navigation" onClick={() => setOpen(!open)}>
            <Icon name={open ? "close" : "menu"} />
          </button>
          <div><span className="header-section">State operations workspace</span><strong>{current?.label ?? "Workspace"}</strong></div>
        </div>
        <div className="header-actions">
          <span className="research-status"><span /> {process.env.NEXT_PUBLIC_REHEARSAL_DATA === "1" ? "Synthetic demo" : "Research prototype"}</span>
          <Link className="icon-button header-alerts" href="/alerts-status" aria-label="Open alert review"><Icon name="notifications_active" /></Link>
          <Link className="icon-button header-settings" href="/settings" aria-label="Connection settings"><Icon name="settings" /></Link>
        </div>
      </header>
      <main id="main-content" className="command-content">{children}</main>
    </div>
  </div>;
}
