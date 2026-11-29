"use client";

import { useMemo } from "react";
import type { NewsItem } from "@/lib/data";
import { useSavedRaw } from "@/lib/store";
import ItemCard from "./ItemCard";

export default function SavedList() {
  const raw = useSavedRaw();
  const items = useMemo(() => {
    try {
      return (Object.values(JSON.parse(raw)) as NewsItem[]).sort((a, b) => b.publishedAt.localeCompare(a.publishedAt));
    } catch {
      return [];
    }
  }, [raw]);

  if (items.length === 0) {
    return <p className="py-10 text-body">Nothing saved yet. Tap “☆ Save” on any story to keep it here.</p>;
  }
  return (
    <div>
      {items.map((item) => (
        <ItemCard key={item.id} item={item} />
      ))}
    </div>
  );
}
