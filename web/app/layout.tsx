import type { Metadata, Viewport } from "next";
import Link from "next/link";
import "./globals.css";
import RolePicker from "@/components/RolePicker";
import ThemeToggle from "@/components/ThemeToggle";
import { themeScript } from "@/lib/theme-script";
import { SECTIONS, getLatest, isSampleData } from "@/lib/data";
import { dateTime } from "@/lib/format";

const SITE_NAME = "AI News Daily";
const base = process.env.NEXT_PUBLIC_BASE_PATH ?? "";

export const metadata: Metadata = {
  title: { default: `${SITE_NAME} — the day's AI news in 5 minutes`, template: `%s · ${SITE_NAME}` },
  description:
    "A free daily digest of AI news, tool releases and trends for developers and tech leads — summarised, sourced and updated every morning.",
  alternates: { types: { "application/rss+xml": `${base}/feed.xml` } },
  manifest: `${base}/manifest.webmanifest`,
  icons: { icon: `${base}/icon.svg` },
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#faf8f3" },
    { media: "(prefers-color-scheme: dark)", color: "#121215" },
  ],
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  const latest = getLatest();
  return (
    <html lang="en" suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: themeScript }} />
      </head>
      <body className="min-h-screen bg-paper text-ink antialiased">
        {isSampleData && (
          <div className="bg-accent px-4 py-1.5 text-center text-xs font-semibold text-white">
            Local preview with SAMPLE data — not real news
          </div>
        )}
        <header className="border-b border-line">
          <div className="mx-auto flex max-w-3xl items-center justify-between gap-4 px-4 pt-6 pb-3">
            <Link href="/" className="group">
              <span className="font-serif text-2xl font-bold tracking-tight sm:text-3xl">
                AI News <span className="text-accent">Daily</span>
              </span>
              <span className="block text-xs text-muted">The day&apos;s AI news in 5 minutes</span>
            </Link>
            <div className="flex items-center gap-2">
              <RolePicker />
              <ThemeToggle />
            </div>
          </div>
          <nav className="mx-auto max-w-3xl overflow-x-auto px-4" aria-label="Sections">
            <ul className="flex gap-5 whitespace-nowrap pb-3 text-sm font-medium text-muted">
              <li><Link href="/" className="hover:text-ink">Today</Link></li>
              {SECTIONS.map((s) => (
                <li key={s.slug}>
                  <Link href={`/${s.slug}/`} className="hover:text-ink">{s.label}</Link>
                </li>
              ))}
              <li><Link href="/archive/" className="hover:text-ink">Archive</Link></li>
              <li><Link href="/saved/" className="hover:text-ink">Saved</Link></li>
            </ul>
          </nav>
        </header>

        <main className="mx-auto max-w-3xl px-4 pb-16">{children}</main>

        <footer className="border-t border-line">
          <div className="mx-auto flex max-w-3xl flex-wrap items-center justify-between gap-3 px-4 py-6 text-xs text-muted">
            <span>{latest ? `Last updated ${dateTime(latest.generatedAt)}` : "First update coming soon"}</span>
            <span className="flex gap-4">
              <Link href="/sources/" className="hover:text-ink">Sources</Link>
              <Link href="/about/" className="hover:text-ink">About & privacy</Link>
              <a href={`${base}/feed.xml`} className="hover:text-ink">RSS</a>
            </span>
          </div>
        </footer>
      </body>
    </html>
  );
}
