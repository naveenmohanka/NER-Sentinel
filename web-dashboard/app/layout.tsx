import type { Metadata } from "next";
import "maplibre-gl/dist/maplibre-gl.css";
import "@fontsource-variable/material-symbols-outlined";
import "./globals.css";
import HelpChatWidget from "@/components/HelpChatWidget";

export const metadata: Metadata = {
  title: "NER-Sentinel - Command Center",
  description:
    "Emergency Response Command Dashboard for Flood & Disaster Management",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="en"
      className="h-full antialiased"
    >
      <body className="min-h-full flex flex-col font-sans bg-[#f6f3f5] text-[#1b1b1d]">
        <div role="note" className="bg-amber-100 text-amber-950 px-4 py-2 text-sm">
          Prototype dashboard · Map, risk assessment and field reports use the configured API. Other screens may contain sample data.
        </div>
        {children}
        <HelpChatWidget />
      </body>
    </html>
  );
}
