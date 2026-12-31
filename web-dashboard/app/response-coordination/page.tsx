"use client";

import Link from "next/link";
import { useAlerts, useReports, reportCount } from "@/lib/command-feed";
import { EmptyState, FeedIndicator, Metric, PageHeading, RouteCard } from "@/components/CommandUI";
import { Icon } from "@/components/Sidebar";

export default function ResponseCoordinationPage() {
  const reports = useReports();
  const alerts = useAlerts();
  const pending = alerts.status === "ready" ? alerts.data.filter(a => a.status === "PENDING").length : "—";
  const approved = alerts.status === "ready" ? alerts.data.filter(a => a.status === "APPROVED").length : "—";
  return <>
    <PageHeading title="Response coordination" description="Coordinate report review, closure-aware road planning and pilot notices.">
      <button className="btn" onClick={() => { reports.refresh(); alerts.refresh(); }}><Icon name="refresh" /> Refresh</button>
    </PageHeading>
    <div className="metric-grid">
      <Metric label="Pending reports" value={reportCount(reports, "PENDING")} icon="pending_actions" detail="Awaiting review" tone="amber" />
      <Metric label="Verified reports" value={reportCount(reports, "VERIFIED")} icon="fact_check" detail="Review recorded" />
      <Metric label="Alert candidates" value={pending} icon="notifications" detail="Awaiting officer approval" tone="blue" />
      <Metric label="Approved notices" value={approved} icon="campaign" detail="Published pilot notices" tone="slate" />
    </div>
    <div className="notice mb-5">Research workspace. This platform cannot assign responders, verify shelter capacity or dispatch emergency services.</div>
    <div className="grid gap-5 xl:grid-cols-2">
      <section className="panel">
        <div className="panel-header"><div><h2>Operational workflow</h2><p>Continue with the verified data available</p></div></div>
        <RouteCard href="/#reports" icon="fact_check" title="Review incoming incidents" detail="Confirm or reject a submitted report and record the reason." />
        <RouteCard href="/roads" icon="route" title="Compare road alternatives" detail="Exclude verified blockages on the partial Gangtok network." />
        <RouteCard href="/alerts-status" icon="notifications_active" title="Review pilot notices" detail="Explicit officer action is required to publish or cancel." />
        <div className="panel-body panel-rule flex flex-wrap gap-3">
          <span className="text-xs font-semibold">Reports</span><FeedIndicator status={reports.status} updated={reports.updated} />
          <span className="text-xs font-semibold">Notices</span><FeedIndicator status={alerts.status} updated={alerts.updated} />
        </div>
      </section>
      <section className="panel">
        <div className="panel-header"><h2>Response resources</h2></div>
        <div className="panel-body">
          <EmptyState icon="groups" title="No validated resource feed" detail="Responder deployment, shelter capacity and agency availability are not connected.">
            <a className="btn" href="https://www.sikkim.gov.in/" target="_blank" rel="noreferrer">Official state guidance <Icon name="open_in_new" /></a>
          </EmptyState>
          <p className="mt-3 text-sm text-slate-600">For road and incident evidence, use the <Link href="/live-situation" className="text-link">live situation view</Link>. Do not treat this prototype as an emergency dispatch system.</p>
        </div>
      </section>
    </div>
  </>;
}
