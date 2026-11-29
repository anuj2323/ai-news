import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = { title: "About & privacy" };

export default function AboutPage() {
  return (
    <article className="pt-8 text-[15px] leading-relaxed text-body">
      <h1 className="font-serif text-3xl font-bold text-ink sm:text-4xl">About AI News Daily</h1>
      <p className="mt-4">
        A free daily digest of AI news for developers, tech leads and anyone curious. Every morning a small program reads
        official feeds and public APIs from AI labs, cloud providers, tech news sites, developer communities and Indian
        outlets. It removes duplicates, picks the stories that matter most, and writes a short summary of each, always
        linking to the original article.
      </p>

      <h2 className="mt-8 font-serif text-xl font-bold text-ink">How it works</h2>
      <ol className="mt-2 list-decimal space-y-1 pl-5">
        <li>Every morning a scheduled job collects new posts from about 50 <Link href="/sources/" className="text-accent hover:underline">sources</Link>.</li>
        <li>It keeps AI stories only, merges the same story from different sites, and ranks them.</li>
        <li>An AI model writes a 2-line summary and a &ldquo;why it matters&rdquo; line for each story.</li>
        <li>The site is rebuilt as plain web pages and published.</li>
      </ol>
      <p className="mt-3">
        AI summaries can contain mistakes. Always check the original article, linked on every story, before acting on it.
      </p>

      <h2 className="mt-8 font-serif text-xl font-bold text-ink">Privacy</h2>
      <ul className="mt-2 list-disc space-y-1 pl-5">
        <li>No account, no sign-up, no cookies.</li>
        <li>Your role choice, saved stories and theme are kept only in your own browser (local storage). They never leave your device.</li>
        <li>The site is hosted on GitHub Pages, which may keep standard server logs such as IP addresses.</li>
      </ul>

      <h2 className="mt-8 font-serif text-xl font-bold text-ink">Report a problem</h2>
      <p className="mt-2">
        Spotted a wrong summary, or want your site removed as a source? Open an issue on{" "}
        <a href="https://github.com/anuj2323/ai-news/issues" target="_blank" rel="noopener noreferrer" className="text-accent hover:underline">
          GitHub
        </a>
        .
      </p>
    </article>
  );
}
