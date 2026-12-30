import type { Metadata } from "next";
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
      <head>
        <link
          rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:opsz,wght,FILL,GRAD@20..48,100..700,0..1,-50..200"
        />
        <link
          rel="stylesheet"
          href="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.css"
        />
      </head>
      <body className="min-h-full flex flex-col font-sans bg-[#f6f3f5] text-[#1b1b1d]">
        <div role="note" className="bg-amber-100 text-amber-950 px-4 py-2 text-sm">
          Prototype dashboard · Map and field reports use the configured API. Other screens may contain sample data.
        </div>
        {children}
        <HelpChatWidget />
      </body>
    </html>
  );
}
