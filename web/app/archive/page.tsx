import type { Metadata } from "next";
import Link from "next/link";
import { getDay, listDays } from "@/lib/data";
import { longDate } from "@/lib/format";

export const metadata: Metadata = { title: "Archive" };

export default function ArchivePage() {
  const days = listDays();
  return (
    <>
      <section className="pt-8">
        <h1 className="font-serif text-3xl font-bold sm:text-4xl">Archive</h1>
        <p className="mt-2 text-body">Every daily edition.</p>
      </section>
      {days.length === 0 ? (
        <p className="py-10 text-body">No editions yet.</p>
      ) : (
        <ul className="mt-6 divide-y divide-line border-y border-line">
          {days.map((date) => {
            const day = getDay(date);
            return (
              <li key={date}>
                <Link href={`/day/${date}/`} className="flex items-baseline justify-between py-3 hover:text-accent">
                  <span className="font-serif text-lg">{longDate(date)}</span>
                  <span className="text-sm text-muted">{day?.items.length ?? 0} stories</span>
                </Link>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
}
