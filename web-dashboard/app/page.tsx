"use client";

import Link from "next/link";
import { useState } from "react";
import type { FieldReport } from "@/lib/sentinel-api";
import Sidebar from "@/components/Sidebar";
import TopNavbar from "@/components/TopNavbar";
import LiveRiskMap from "@/components/LiveRiskMap";
import ActiveIncidentsLog from "@/components/ActiveIncidentsLog";

export default function DashboardPage() {
  const [located, locate] = useState<FieldReport | null>(null);
  return (
    <div className="flex min-h-screen bg-[#f6f3f5] text-[#1b1b1d] antialiased">
      {/* Left Sidebar Navigation */}
      <div className="hidden md:block"><Sidebar /></div>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-h-screen overflow-x-hidden">
        {/* Top Header Bar */}
        <TopNavbar title="Command Dashboard" />

        {/* Dashboard Canvas Area */}
        <main className="flex-1 p-3 md:p-8 space-y-6 overflow-y-auto">
          <Link className="flex items-center justify-between gap-4 rounded-xl bg-slate-900 px-5 py-4 text-white"
            href="/roads">
            <span><strong>Gangtok road planner</strong><span className="block text-sm text-slate-300">
              Review reported closures and compare routes</span></span>
            <span aria-hidden="true">→</span>
          </Link>
          <LiveRiskMap located={located} />

          {/* Active Incidents Log Section */}
          <ActiveIncidentsLog locate={locate} />
        </main>
      </div>
    </div>
  );
}
