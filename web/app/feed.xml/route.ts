import { getLatest, listDays, getDay } from "@/lib/data";

// Written to out/feed.xml at build time.
export const dynamic = "force-static";

const SITE_URL = (process.env.SITE_URL ?? "https://anuj2323.github.io/ai-news").replace(/\/$/, "");

function esc(s: string): string {
  return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

export function GET() {
  const latest = getLatest();
  const items = listDays()
    .slice(0, 3)
    .flatMap((date) => {
      const day = getDay(date);
      if (!day) return [];
      const byId = new Map(day.items.map((i) => [i.id, i]));
      return day.top.map((id) => byId.get(id)).filter((i) => i !== undefined);
    });

  const xml = `<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0">
<channel>
<title>AI News Daily</title>
<link>${SITE_URL}/</link>
<description>The day's top AI stories, summarised and linked to their sources.</description>
<language>en</language>
${latest ? `<lastBuildDate>${new Date(latest.generatedAt).toUTCString()}</lastBuildDate>` : ""}
${items
  .map(
    (i) => `<item>
<title>${esc(i.title)}</title>
<link>${esc(i.url)}</link>
<guid isPermaLink="false">${i.id}</guid>
<pubDate>${new Date(i.publishedAt).toUTCString()}</pubDate>
<description>${esc(`${i.summary}${i.whyItMatters ? ` Why it matters: ${i.whyItMatters}` : ""} (Source: ${i.source})`)}</description>
</item>`,
  )
  .join("\n")}
</channel>
</rss>`;

  return new Response(xml, { headers: { "Content-Type": "application/rss+xml; charset=utf-8" } });
}
