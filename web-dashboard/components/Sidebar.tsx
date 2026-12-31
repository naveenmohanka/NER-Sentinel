"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import CivicMark from "./CivicMark";

export const navigation = [
  { label: "Overview", href: "/", icon: "dashboard", group: "Monitoring" },
  { label: "Live situation", href: "/live-situation", icon: "public", group: "Monitoring" },
  { label: "Risk assessment", href: "/risk-assessment", icon: "monitoring", group: "Monitoring" },
  { label: "Road planning", href: "/roads", icon: "route", group: "Operations" },
  { label: "Report hazard", href: "/report-hazard", icon: "report_problem", group: "Operations" },
  { label: "Response coordination", href: "/response-coordination", icon: "groups", group: "Operations" },
  { label: "Alerts & status", href: "/alerts-status", icon: "notifications_active", group: "Operations" },
  { label: "Connection settings", href: "/settings", icon: "settings", group: "Workspace" },
];

export function Icon({ name, className = "" }: { name: string; className?: string }) {
  return <span aria-hidden="true" className={"material-symbols-outlined " + className}>{name}</span>;
}

export default function Sidebar({ mobileOpen = false, close }: { mobileOpen?: boolean; close?: () => void }) {
  const path = usePathname();
  return <aside className={"command-sidebar " + (mobileOpen ? "mobile-open" : "")} id="command-navigation">
    <Link href="/" className="sidebar-brand" onClick={close}>
      <span className="brand-symbol"><CivicMark /></span>
      <span><strong>NER Sentinel</strong><small>Disaster intelligence</small></span>
    </Link>
    <nav className="sidebar-navigation" aria-label="Main navigation">
      {["Monitoring", "Operations", "Workspace"].map(group => <div key={group} className="nav-group">
        <p>{group}</p>
        {navigation.filter(item => item.group === group).map(item => <Link
          key={item.href} href={item.href} className={path === item.href ? "active" : ""}
          aria-current={path === item.href ? "page" : undefined} onClick={close}>
          <Icon name={item.icon} /><span>{item.label}</span>
        </Link>)}
      </div>)}
    </nav>
    <div className="sidebar-bottom">
      <div className="workspace-scope"><Icon name="location_on" /><div><strong>Gangtok, Sikkim</strong><small>Pilot coverage area</small></div></div>
      <div className="sidebar-guidance">
        <p>Research workspace. No emergency dispatch capability.</p>
        <a href="https://www.sikkim.gov.in/" target="_blank" rel="noreferrer">Official state guidance <Icon name="open_in_new" /></a>
      </div>
    </div>
  </aside>;
}
