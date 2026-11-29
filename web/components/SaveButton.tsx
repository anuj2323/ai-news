"use client";

import type { NewsItem } from "@/lib/data";
import { readSaved, writeSaved } from "@/lib/roles";
import { useSavedRaw } from "@/lib/store";

export default function SaveButton({ item }: { item: NewsItem }) {
  const raw = useSavedRaw();
  const saved = raw.includes(`"${item.id}"`);

  function toggle() {
    const all = readSaved();
    if (all[item.id]) delete all[item.id];
    else all[item.id] = item;
    writeSaved(all);
  }

  return (
    <button
      type="button"
      onClick={toggle}
      aria-pressed={saved}
      className="ml-auto rounded-full border border-line px-2.5 py-0.5 font-medium text-ink transition hover:border-accent hover:text-accent"
    >
      {saved ? "★ Saved" : "☆ Save"}
    </button>
  );
}
