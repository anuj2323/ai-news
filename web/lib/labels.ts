import type { Category, Topic } from "./data";

// Plain constants, safe to use in client components (no Node.js imports here).

export const SECTIONS: { slug: Category; label: string; blurb: string }[] = [
  { slug: "news", label: "News", blurb: "Launches, announcements and the big stories from AI labs and tech news." },
  { slug: "tools", label: "Tools & releases", blurb: "New versions of the AI tools, SDKs and cloud services developers use." },
  { slug: "trends", label: "Trends", blurb: "What developers are discussing and trying right now." },
  { slug: "india", label: "India", blurb: "AI news from Indian companies, startups and government." },
];

export const TOPIC_LABELS: Record<Topic, string> = {
  agents: "Agents",
  coding: "Coding",
  models: "Models",
  cloud: "Cloud & chips",
  policy: "Policy",
  business: "Business",
  research: "Research",
  general: "General",
};

