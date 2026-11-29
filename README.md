# AI News Daily

A free daily digest of AI news, tool releases and trends — summarised, sourced and published every morning.

**Live site:** https://anuj2323.github.io/ai-news/

## How it works

```
Every morning (GitHub Actions, 3:47 AM IST)
  1. pipeline/   Java 21 job reads ~35 sources (RSS feeds, GitHub releases, Hacker News)
  2.             keeps new AI stories, merges duplicates, ranks them
  3.             writes summaries (AI model if configured, otherwise short excerpts)
  4. data/       saves data/days/<date>.json and data/latest.json, commits them
  5. web/        Next.js builds the whole site as plain HTML from that JSON
  6.             GitHub Pages publishes it
```

Visitors get ready-made HTML pages. No API calls happen when someone opens the site.

## Repo layout

| Folder | What's in it |
| --- | --- |
| `config/sources.json` | The list of sources. Add a feed by adding one line. |
| `pipeline/` | Java 21 news job, no external libraries. `SelfTest` runs unit and end-to-end checks. |
| `data/` | Daily JSON written by the pipeline (one file per day). |
| `web/` | Next.js 16 website, static export. `fixtures/data` has sample data for local work. |
| `.github/workflows/` | `daily.yml` (update and deploy), `ci.yml` (checks on pull requests). |

## Turn on AI summaries (free)

Without a key, the site shows short excerpts from each source. To get AI-written summaries and "why it matters" lines:

1. Create a free API key in [Google AI Studio](https://aistudio.google.com/).
2. In this repo: **Settings → Secrets and variables → Actions**
   - **Secrets** tab → New secret `AI_API_KEY` = your key
   - **Variables** tab → New variable `AI_MODEL` = a current Flash or Flash-Lite model ID, copied from AI Studio
3. Run the workflow once: **Actions → Daily update and deploy → Run workflow**.

The job calls the Gemini API through its OpenAI-compatible endpoint (`https://generativelanguage.googleapis.com/v1beta/openai`).
Any OpenAI-compatible API works: set the variable `AI_BASE_URL` to point elsewhere (for example Ollama at `http://localhost:11434/v1` when running locally).
Free-tier prompts may be used by the provider to improve its products. That's fine here, because every story is public news.

## Run it locally

```bash
# Pipeline (needs Java 21)
cd pipeline
javac -d build $(find src test -name "*.java")
java -cp build news.SelfTest              # tests
cd .. && java -cp pipeline/build news.Main   # fetches real news into data/

# Website (needs Node 22)
cd web
npm ci
npm run dev                               # http://localhost:3000, reads ../data
SAMPLE_DATA=1 DATA_DIR=fixtures/data npm run dev   # with sample data
```

## Costs

$0. GitHub Actions on standard runners and GitHub Pages are free for public repos. The free AI tier has daily limits; the job summarises at most 100 stories a day in batches of 10.

## Content rules

- Summaries only (at most about 45 words), always with the source name and a link to the original.
- Official feeds and public APIs only; no scraping.
- To report a wrong summary or ask for a source to be removed, open an issue.
