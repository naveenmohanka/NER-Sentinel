import type { Metadata } from "next";
import "maplibre-gl/dist/maplibre-gl.css";
import "@fontsource-variable/material-symbols-outlined";
import "./globals.css";
import "./civic.css";
import CommandShell from "@/components/CommandShell";
import AuthBoundary from "@/components/AuthBoundary";

export const metadata: Metadata = {
  title: "NER Sentinel | Command Centre",
  description: "Disaster intelligence pilot: field reports, road planning and officer-reviewed notices.",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return <html lang="en" className="h-full antialiased">
    <body>{process.env.NEXT_PUBLIC_READ_ONLY_PREVIEW === "true" ? children :
      <AuthBoundary><CommandShell>{children}</CommandShell></AuthBoundary>}</body>
  </html>;
}
