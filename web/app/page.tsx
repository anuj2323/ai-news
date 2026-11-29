import Link from "next/link";
import RankedList from "@/components/RankedList";
import { SECTIONS, getLatest } from "@/lib/data";
import { longDate } from "@/lib/format";

export default function Home() {
  const day = getLatest();

  if (!day) {
    return (
      <section className="py-16 text-center">
        <h1 className="font-serif text-3xl font-bold">The first edition is on its way</h1>
        <p className="mt-3 text-body">The news job runs every morning. Check back soon.</p>
      </section>
    );
  }

  const byId = new Map(day.items.map((i) => [i.id, i]));
  const top = day.top.map((id) => byId.get(id)).filter((i) => i !== undefined);

  return (
    <>
      <section className="pt-8">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-accent">Today&apos;s brief</p>
        <h1 className="mt-1 font-serif text-3xl font-bold sm:text-4xl">{longDate(day.date)}</h1>
        <p className="mt-2 text-sm text-muted">
          The {top.length} stories to know today · {day.items.length} stories in all
          {day.aiSummaries ? " · Summaries written by AI, each linked to its source" : " · Short excerpts from each source, linked to the original"}
        </p>
        <div className="mt-4">
          <RankedList items={top} numbered />
        </div>
      </section>

      {SECTIONS.map((section) => {
        const items = day.items.filter((i) => i.category === section.slug && !day.top.includes(i.id)).slice(0, 4);
        if (items.length === 0) return null;
        return (
          <section key={section.slug} className="mt-12">
            <div className="flex items-baseline justify-between border-b-2 border-ink pb-2">
              <h2 className="font-serif text-2xl font-bold">{section.label}</h2>
              <Link href={`/${section.slug}/`} className="text-sm font-medium text-accent hover:underline">
                All {section.label.toLowerCase()} →
              </Link>
            </div>
            <RankedList items={items} />
          </section>
        );
      })}
    </>
  );
}
