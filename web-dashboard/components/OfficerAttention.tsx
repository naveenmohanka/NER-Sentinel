"use client";

import Link from "next/link";
import { targetHref } from "@/lib/fragment-target";
import { type Feed, type PilotAlert, timeLabel } from "@/lib/command-feed";
import { FeedIndicator, FeedProblem, StatusPill } from "./CommandUI";
import { Icon } from "./Sidebar";

export default function OfficerAttention({ feed }: { feed: Feed<PilotAlert> }) {
  const items = [...feed.data].filter(a => a.status === "PENDING" || a.status === "APPROVED")
    .sort((a, b) => Number(b.status === "PENDING") - Number(a.status === "PENDING") || b.createdAt - a.createdAt)
    .slice(0, 3);
  return <section className="attention-panel" aria-labelledby="attention-title">
    <div className="attention-heading">
      <div className="attention-heading-main">
        <span className="attention-symbol"><Icon name="notifications_active" /></span>
        <div><p className="eyebrow">Officer workspace</p><h2 id="attention-title">Alert attention queue</h2>
          <p>Review pending notices and monitor approved updates.</p></div>
      </div>
      <Link className="btn" href="/alerts-status">Open alert review <Icon name="arrow_forward" /></Link>
    </div>
    <div className="attention-content">
      <div className="attention-feed"><FeedIndicator status={feed.status} updated={feed.updated} /></div>
      {feed.status !== "ready" ? <FeedProblem status={feed.status} subject="alert queue" retry={feed.refresh} />
        : !items.length ? <div className="attention-empty"><Icon name="notifications_none" />
          <div><strong>No pending or approved notices</strong><p>New pilot notices will appear here when available.</p></div></div>
        : <div className="attention-list">{items.map(a => <a key={a.id} href={targetHref("/alerts-status", "alert", a.id)} className="attention-item">
          <span className={"attention-marker " + (a.status === "PENDING" ? "pending" : "approved")}><Icon name="campaign" /></span>
          <span className="attention-copy"><span className="attention-item-title">{a.zone} <StatusPill status={a.status} /></span>
            <span>{a.messages.en}</span><small>Created {timeLabel(a.createdAt)} · Expires {timeLabel(a.expiresAt)}</small></span>
          <Icon name="chevron_right" />
        </a>)}</div>}
    </div>
  </section>;
}
