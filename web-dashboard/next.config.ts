import type { NextConfig } from "next";

const preview = process.env.NEXT_PUBLIC_READ_ONLY_PREVIEW === "true";
const nextConfig: NextConfig = {
  async redirects() {
    if (!preview) return [];
    return ["/live-situation", "/risk-assessment", "/roads", "/report-hazard",
      "/response-coordination", "/alerts-status", "/settings", "/auth/callback"]
      .map(source => ({ source, destination: "/", permanent: false }));
  },
};

export default nextConfig;
