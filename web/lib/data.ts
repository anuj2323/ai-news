import fs from "node:fs";
import path from "node:path";
export { SECTIONS, TOPIC_LABELS } from "./labels";

// All of this runs at build time only (Server Components during `next build`).
// The browser never calls these functions — it receives the finished HTML.

export type Category = "news" | "tools" | "trends" | "india";
export type Topic = "agents" | "coding" | "models" | "cloud" | "policy" | "business" | "research" | "general";

export interface NewsItem {
  id: string;
  title: string;
  url: string;
  source: string;
  sourceId: string;
  category: Category;
  topic: Topic;
  publishedAt: string;
  summary: string;
  whyItMatters: string;
  score: number;
  points?: number;
  discussionUrl?: string;
  alsoCoveredBy: { source: string; url: string }[];
}

export interface Day {
  date: string;
  generatedAt: string;
  aiSummaries: boolean;
  counts: Record<Category, number>;
  top: string[];
  items: NewsItem[];
}

export interface SourceStatus {
  id: string;
  name: string;
  type: string;
  ok: boolean;
  entriesRead?: number;
  newAiItems?: number;
  error?: string;
  checkedAt: string;
}

const repoRoot = path.resolve(process.cwd(), "..");
const dataDir = process.env.DATA_DIR ? path.resolve(process.env.DATA_DIR) : path.join(repoRoot, "data");
const configFile = path.join(repoRoot, "config", "sources.json");

function readJson<T>(file: string): T | null {
  try {
    return JSON.parse(fs.readFileSync(file, "utf8")) as T;
  } catch {
    return null;
  }
}

export function listDays(): string[] {
  const index = readJson<{ days: string[] }>(path.join(dataDir, "index.json"));
  return index?.days ?? [];
}

export function getDay(date: string): Day | null {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return null;
  return readJson<Day>(path.join(dataDir, "days", `${date}.json`));
}

export function getLatest(): Day | null {
  return readJson<Day>(path.join(dataDir, "latest.json"));
}

/** Items of one section from the last `days` days, newest day first, best items first within a day. */
export function getSection(category: Category, days = 7): { date: string; items: NewsItem[] }[] {
  return listDays()
    .slice(0, days)
    .map((date) => ({ date, items: (getDay(date)?.items ?? []).filter((i) => i.category === category) }))
    .filter((d) => d.items.length > 0);
}

export function getSourceStatus(): { checkedAt: string; sources: SourceStatus[] } | null {
  return readJson(path.join(dataDir, "sources-status.json"));
}

export interface ConfiguredSource {
  name: string;
  url: string;
  kind: string;
  category: string;
}

export function getConfiguredSources(): ConfiguredSource[] {
  const cfg = readJson<{
    feeds?: { name: string; url: string; category: string; enabled?: boolean }[];
    githubReleases?: { name: string; repo: string; category: string }[];
    hackerNews?: { enabled?: boolean };
  }>(configFile);
  if (!cfg) return [];
  const out: ConfiguredSource[] = [];
  for (const f of cfg.feeds ?? []) {
    if (f.enabled === false) continue;
    out.push({ name: f.name, url: f.url, kind: "RSS feed", category: f.category });
  }
  for (const g of cfg.githubReleases ?? []) {
    out.push({ name: g.name, url: `https://github.com/${g.repo}/releases`, kind: "GitHub releases", category: g.category });
  }
  if (cfg.hackerNews?.enabled !== false) {
    out.push({ name: "Hacker News", url: "https://news.ycombinator.com", kind: "Hacker News API", category: "trends" });
  }
  return out;
}

export const isSampleData = process.env.SAMPLE_DATA === "1";
