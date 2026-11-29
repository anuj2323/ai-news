import type { Metadata } from "next";
import { getConfiguredSources, getSourceStatus } from "@/lib/data";
import { dateTime } from "@/lib/format";

export const metadata: Metadata = { title: "Sources" };

export default function SourcesPage() {
  const sources = getConfiguredSources();
  const status = getSourceStatus();
  const byName = new Map((status?.sources ?? []).map((s) => [s.name, s]));

  return (
    <>
      <section className="pt-8">
        <h1 className="font-serif text-3xl font-bold sm:text-4xl">Sources</h1>
        <p className="mt-2 text-body">
          Every story comes from one of these official feeds or public APIs. We show a short summary and always link
          to the original. {status ? `Last checked ${dateTime(status.checkedAt)}.` : ""}
        </p>
      </section>
      <div className="mt-6 overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="border-b-2 border-ink text-xs uppercase tracking-wide text-muted">
            <tr>
              <th className="py-2 pr-4">Source</th>
              <th className="py-2 pr-4">How we read it</th>
              <th className="py-2 pr-4">Section</th>
              <th className="py-2">Last run</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {sources.map((s) => {
              const st = byName.get(s.name);
              return (
                <tr key={s.name + s.url}>
                  <td className="py-2 pr-4">
                    <a href={s.url} target="_blank" rel="noopener noreferrer" className="font-medium text-ink hover:text-accent">
                      {s.name}
                    </a>
                  </td>
                  <td className="py-2 pr-4 text-muted">{s.kind}</td>
                  <td className="py-2 pr-4 capitalize text-muted">{s.category}</td>
                  <td className="py-2 text-muted">
                    {!st ? "—" : st.ok ? `OK · ${st.newAiItems ?? 0} new` : <span title={st.error}>Unavailable</span>}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </>
  );
}
