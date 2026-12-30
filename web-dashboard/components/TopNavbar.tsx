import Link from "next/link";

export default function TopNavbar({ title = "Command Dashboard" }: { title?: string }) {
  return (
    <header className="sticky top-0 z-20 flex h-16 items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 md:px-6">
      <h2 className="text-lg font-bold tracking-tight md:text-xl">{title}</h2>
      <Link href="/" className="text-sm font-semibold text-teal-800 underline md:hidden">Dashboard</Link>
      <span className="hidden text-sm text-slate-600 md:inline">Research prototype · Alerts disabled</span>
    </header>
  );
}
