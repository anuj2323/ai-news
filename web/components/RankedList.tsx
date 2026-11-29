"use client";

import type { NewsItem } from "@/lib/data";
import { rankForRole } from "@/lib/roles";
import { useRole } from "@/lib/store";
import ItemCard from "./ItemCard";

// The HTML arrives already rendered in the default order (good for search engines and first paint).
// After the page loads, this reorders the list for the reader's chosen role.
export default function RankedList({ items, numbered = false }: { items: NewsItem[]; numbered?: boolean }) {
  const role = useRole();
  const ordered = rankForRole(items, role);
  return (
    <div>
      {ordered.map((item, i) => (
        <ItemCard key={item.id} item={item} rank={numbered ? i + 1 : undefined} />
      ))}
    </div>
  );
}
