import type { NewsItem } from "@/lib/data";
import { TOPIC_LABELS } from "@/lib/labels";
import { dateTime } from "@/lib/format";
import SaveButton from "./SaveButton";

// Used both in server-rendered lists and inside client lists, so no server-only code here.
export default function ItemCard({ item, rank }: { item: NewsItem; rank?: number }) {
  return (
    <article className="group grid grid-cols-[auto_1fr] gap-x-4 border-b border-line py-5 last:border-b-0">
      <div className="w-7 pt-1 text-right font-mono text-sm text-faint">{rank ?? ""}</div>
      <div className="min-w-0">
        <p className="mb-1 flex flex-wrap items-center gap-x-2 text-xs text-muted">
          <span className="font-semibold uppercase tracking-wide text-ink">{item.source}</span>
          <span aria-hidden>·</span>
          <time dateTime={item.publishedAt}>{dateTime(item.publishedAt)}</time>
        </p>
        <h3 className="font-serif text-lg leading-snug text-ink sm:text-xl">
          <a href={item.url} target="_blank" rel="noopener noreferrer" className="decoration-accent decoration-2 underline-offset-4 hover:underline">
            {item.title}
          </a>
        </h3>
        {item.summary && <p className="mt-2 text-[15px] leading-relaxed text-body">{item.summary}</p>}
        {item.whyItMatters && (
          <p className="mt-2 border-l-2 border-accent pl-3 text-sm leading-relaxed text-body">
            <span className="font-semibold text-ink">Why it matters: </span>
            {item.whyItMatters}
          </p>
        )}
        <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-2 text-xs text-muted">
          <span className="rounded-full bg-chip px-2.5 py-0.5 font-medium text-ink">{TOPIC_LABELS[item.topic] ?? item.topic}</span>
          {item.alsoCoveredBy.length > 0 && (
            <span>
              Also covered by{" "}
              {item.alsoCoveredBy.slice(0, 3).map((a, i) => (
                <span key={a.url}>
                  {i > 0 && ", "}
                  <a href={a.url} target="_blank" rel="noopener noreferrer" className="underline underline-offset-2 hover:text-ink">
                    {a.source}
                  </a>
                </span>
              ))}
              {item.alsoCoveredBy.length > 3 && ` +${item.alsoCoveredBy.length - 3}`}
            </span>
          )}
          {item.discussionUrl && (
            <a href={item.discussionUrl} target="_blank" rel="noopener noreferrer" className="underline underline-offset-2 hover:text-ink">
              {item.points ? `${item.points} points on Hacker News` : "Discussion"}
            </a>
          )}
          <SaveButton item={item} />
        </div>
      </div>
    </article>
  );
}
