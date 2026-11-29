import type { Metadata } from "next";
import { notFound } from "next/navigation";
import RankedList from "@/components/RankedList";
import { SECTIONS, getSection, type Category } from "@/lib/data";
import { longDate } from "@/lib/format";

// Only these four section pages exist; anything else is a 404.
export const dynamicParams = false;

export function generateStaticParams() {
  return SECTIONS.map((s) => ({ section: s.slug }));
}

export async function generateMetadata({ params }: PageProps<"/[section]">): Promise<Metadata> {
  const { section } = await params;
  const meta = SECTIONS.find((s) => s.slug === section);
  return { title: meta?.label ?? "Section", description: meta?.blurb };
}

export default async function SectionPage({ params }: PageProps<"/[section]">) {
  const { section } = await params;
  const meta = SECTIONS.find((s) => s.slug === section);
  if (!meta) notFound();
  const days = getSection(meta.slug as Category, 7);

  return (
    <>
      <section className="pt-8">
        <h1 className="font-serif text-3xl font-bold sm:text-4xl">{meta.label}</h1>
        <p className="mt-2 text-body">{meta.blurb}</p>
        <p className="mt-1 text-sm text-muted">Last 7 days, newest first.</p>
      </section>
      {days.length === 0 && <p className="py-10 text-body">Nothing here yet. Check back after the next morning update.</p>}
      {days.map((d) => (
        <section key={d.date} className="mt-10">
          <h2 className="border-b-2 border-ink pb-2 font-serif text-xl font-bold">{longDate(d.date)}</h2>
          <RankedList items={d.items} />
        </section>
      ))}
    </>
  );
}
