import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import ItemCard from "@/components/ItemCard";
import { SECTIONS, getDay, listDays } from "@/lib/data";
import { longDate } from "@/lib/format";

export const dynamicParams = false;

export function generateStaticParams() {
  const days = listDays();
  // A static export needs at least one page per dynamic route; "none" renders a friendly empty page.
  return days.length > 0 ? days.map((date) => ({ date })) : [{ date: "none" }];
}

export async function generateMetadata({ params }: PageProps<"/day/[date]">): Promise<Metadata> {
  const { date } = await params;
  return { title: date === "none" ? "Archive" : `AI news for ${longDate(date)}` };
}

export default async function DayPage({ params }: PageProps<"/day/[date]">) {
  const { date } = await params;
  if (date === "none") {
    return <p className="py-16 text-body">No editions yet.</p>;
  }
  const day = getDay(date);
  if (!day) notFound();

  const days = listDays();
  const i = days.indexOf(date);
  const newer = i > 0 ? days[i - 1] : null;
  const older = i >= 0 && i < days.length - 1 ? days[i + 1] : null;

  return (
    <>
      <section className="pt-8">
        <p className="text-xs font-semibold uppercase tracking-[0.2em] text-accent">Edition</p>
        <h1 className="mt-1 font-serif text-3xl font-bold sm:text-4xl">{longDate(day.date)}</h1>
        <p className="mt-2 text-sm text-muted">{day.items.length} stories</p>
      </section>
      {SECTIONS.map((section) => {
        const items = day.items.filter((it) => it.category === section.slug);
        if (items.length === 0) return null;
        return (
          <section key={section.slug} className="mt-10">
            <h2 className="border-b-2 border-ink pb-2 font-serif text-2xl font-bold">{section.label}</h2>
            {items.map((item) => (
              <ItemCard key={item.id} item={item} />
            ))}
          </section>
        );
      })}
      <nav className="mt-12 flex justify-between text-sm font-medium text-accent">
        {older ? <Link href={`/day/${older}/`}>← {longDate(older)}</Link> : <span />}
        {newer ? <Link href={`/day/${newer}/`}>{longDate(newer)} →</Link> : <span />}
      </nav>
    </>
  );
}
