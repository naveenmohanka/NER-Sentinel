"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

interface NavItem {
  label: string;
  icon: string;
  href: string;
}

const navItems: NavItem[] = [
  { label: "Dashboard", icon: "dashboard", href: "/" },
  { label: "Live Situation", icon: "public", href: "/live-situation" },
  { label: "Risk Assessment", icon: "monitoring", href: "/risk-assessment" },
  { label: "Road Planning", icon: "route", href: "/roads" },
  { label: "Report Hazard", icon: "report_problem", href: "/report-hazard" },
  { label: "Response Coordination", icon: "groups", href: "/response-coordination" },
  { label: "Alerts & Status", icon: "notifications_active", href: "/alerts-status" },
  { label: "Settings", icon: "settings", href: "/settings" },
];

export default function Sidebar() {
  const pathname = usePathname();

  return (
    <aside className="w-[260px] min-w-[260px] bg-[#131b2e] text-white flex flex-col justify-between h-screen overflow-y-auto sticky top-0 border-r border-[#263352] z-30 select-none">
      {/* Brand Header */}
      <div>
        <div className="px-5 pt-6 pb-5 flex items-center gap-3">
          <span
            className="material-symbols-outlined text-white text-[32px]"
            style={{ fontVariationSettings: "'FILL' 1" }}
          >
            shield
          </span>
          <div>
            <h1 className="text-xl font-bold text-white tracking-tight leading-tight">
              NER-Sentinel
            </h1>
            <p className="text-xs text-[#7c839b] font-medium tracking-wide">
              Emergency Response
            </p>
          </div>
        </div>

        {/* Navigation Links */}
        <nav className="px-2.5 space-y-1 mt-2">
          {navItems.map((item) => {
            const isActive =
              item.href === "/"
                ? pathname === "/"
                : item.href !== "#" && pathname.startsWith(item.href);

            return (
              <Link
                key={item.label}
                href={item.href}
                className={`flex items-center gap-3 px-3.5 py-2.5 rounded-lg text-sm font-medium transition-all duration-150 ${
                  isActive
                    ? "bg-[#3d4b68] text-white shadow-sm"
                    : "text-[#8f9bb3] hover:text-white hover:bg-white/10"
                }`}
              >
                <span className="material-symbols-outlined text-[20px]">
                  {item.icon}
                </span>
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>
      </div>

      <div className="m-3 rounded-lg border border-slate-700 bg-slate-800 p-4">
        <p className="text-sm font-semibold">Prototype workspace</p>
        <p className="mt-1 text-xs leading-5 text-slate-300">
          This dashboard cannot dispatch responders. Refer to local authorities for official instructions.
        </p>
        <a href="https://www.sikkim.gov.in/" className="mt-3 inline-block text-xs text-teal-200 underline">
          Government of Sikkim
        </a>
      </div>
    </aside>
  );
}
