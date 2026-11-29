import type { NewsItem, Topic } from "./data";

export type Role = "everyone" | "developer" | "lead" | "student" | "product" | "business";

export const ROLES: { id: Role; label: string }[] = [
  { id: "everyone", label: "Everyone" },
  { id: "developer", label: "Developer" },
  { id: "lead", label: "Engineering lead" },
  { id: "student", label: "Student" },
  { id: "product", label: "Product" },
  { id: "business", label: "Business" },
];

// How much each role cares about each topic (0 = no boost).
const WEIGHTS: Record<Role, Partial<Record<Topic, number>>> = {
  everyone: {},
  developer: { coding: 3, agents: 3, models: 2, cloud: 2, research: 1 },
  lead: { agents: 3, coding: 2, cloud: 2, policy: 2, business: 2, models: 2 },
  student: { models: 3, research: 3, coding: 2, agents: 2 },
  product: { business: 3, models: 2, agents: 2, policy: 2 },
  business: { business: 3, policy: 3, models: 1, cloud: 1 },
};

export function rankForRole(items: NewsItem[], role: Role): NewsItem[] {
  if (role === "everyone") return items;
  const w = WEIGHTS[role];
  return [...items].sort((a, b) => b.score + (w[b.topic] ?? 0) * 8 - (a.score + (w[a.topic] ?? 0) * 8));
}

export const ROLE_KEY = "ainews:role";
export const SAVED_KEY = "ainews:saved";
export const ROLE_EVENT = "ainews:role-changed";
export const SAVED_EVENT = "ainews:saved-changed";

export function readRole(): Role {
  try {
    const r = localStorage.getItem(ROLE_KEY) as Role | null;
    return r && ROLES.some((x) => x.id === r) ? r : "everyone";
  } catch {
    return "everyone";
  }
}

export function readSaved(): Record<string, NewsItem> {
  try {
    return JSON.parse(localStorage.getItem(SAVED_KEY) ?? "{}");
  } catch {
    return {};
  }
}

export function writeSaved(saved: Record<string, NewsItem>) {
  try {
    localStorage.setItem(SAVED_KEY, JSON.stringify(saved));
  } catch {
    /* storage full or blocked — saving is a convenience only */
  }
  window.dispatchEvent(new Event(SAVED_EVENT));
}
