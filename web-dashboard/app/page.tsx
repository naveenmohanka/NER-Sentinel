"use client";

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
          {/* Live Risk & Connectivity Map */}
          <LiveRiskMap located={located} />

          {/* Active Incidents Log Section */}
          <ActiveIncidentsLog locate={locate} />
        </main>
      </div>
    </div>
  );
}
