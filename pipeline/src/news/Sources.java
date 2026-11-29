package news;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Reads every configured source. Each reader turns its source into the same Item shape,
 * so everything after this step is shared.
 */
public final class Sources {

    private final Http http;
    private final String githubToken;
    private final Instant since;
    public final List<Map<String, Object>> status = new ArrayList<>();

    public Sources(Http http, String githubToken, Instant since) {
        this.http = http;
        this.githubToken = githubToken;
        this.since = since;
    }

    // ---------- RSS / Atom ----------

    public List<Item> readFeed(Map<String, Object> cfg) {
        String id = Json.str(cfg, "id");
        String name = Json.str(cfg, "name");
        List<Item> items = new ArrayList<>();
        try {
            String xml = http.get(Json.str(cfg, "url"), Map.of());
            List<Feeds.Entry> entries = Feeds.parse(xml);
            boolean aiOnly = Json.bool(cfg, "aiOnly", false);
            for (Feeds.Entry e : entries) {
                if (e.publishedAt().isBefore(since)) continue;
                if (!aiOnly && !Text.isAboutAi(e.title(), e.text())) continue;
                Item it = base(cfg);
                it.title = e.title();
                it.url = e.url();
                it.publishedAt = e.publishedAt();
                it.rawText = e.text();
                items.add(it);
            }
            ok(id, name, "rss", entries.size(), items.size());
        } catch (Exception ex) {
            fail(id, name, "rss", ex);
        }
        return items;
    }

    // ---------- GitHub releases ----------

    public List<Item> readGithubRelease(Map<String, Object> cfg) {
        String repo = Json.str(cfg, "repo");
        String name = Json.str(cfg, "name");
        String id = "gh-" + repo.replace('/', '-');
        List<Item> items = new ArrayList<>();
        try {
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Accept", "application/vnd.github+json");
            if (githubToken != null && !githubToken.isBlank()) headers.put("Authorization", "Bearer " + githubToken);
            String body = http.get("https://api.github.com/repos/" + repo + "/releases?per_page=10", headers);
            List<Object> releases = Json.parseArray(body);
            // Only the newest stable release per repo, so a busy repo can't flood the feed.
            for (Object o : releases) {
                @SuppressWarnings("unchecked")
                Map<String, Object> r = (Map<String, Object>) o;
                if (Json.bool(r, "draft", false) || Json.bool(r, "prerelease", false)) continue;
                Instant published = Feeds.parseDate(Json.str(r, "published_at"));
                if (published == null || published.isBefore(since)) break;
                String tag = Json.str(r, "tag_name");
                Item it = base(cfg);
                it.sourceId = id;
                it.sourceName = name;
                it.title = name + " " + tag + " released";
                it.url = Json.str(r, "html_url");
                it.publishedAt = published;
                it.rawText = Text.cleanMarkdown(Json.str(r, "body"));
                items.add(it);
                break;
            }
            ok(id, name, "github", releases.size(), items.size());
        } catch (Exception ex) {
            fail(id, name, "github", ex);
        }
        return items;
    }

    // ---------- Hacker News ----------

    public List<Item> readHackerNews(Map<String, Object> cfg) {
        String id = "hackernews";
        String name = "Hacker News";
        List<Item> items = new ArrayList<>();
        long minPoints = Json.num(cfg, "minPoints", 80);
        int topN = (int) Json.num(cfg, "topN", 150);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Object> ids = Json.parseArray(http.get("https://hacker-news.firebaseio.com/v0/topstories.json", Map.of()));
            List<Future<Map<String, Object>>> futures = new ArrayList<>();
            for (int i = 0; i < Math.min(topN, ids.size()); i++) {
                String storyId = ids.get(i).toString();
                futures.add(pool.submit(() -> Json.parseObject(
                        http.get("https://hacker-news.firebaseio.com/v0/item/" + storyId + ".json", Map.of()))));
            }
            for (Future<Map<String, Object>> fut : futures) {
                Map<String, Object> s;
                try { s = fut.get(); } catch (Exception e) { continue; }
                if (s == null || !"story".equals(Json.str(s, "type"))) continue;
                String title = Json.str(s, "title");
                long score = Json.num(s, "score", 0);
                Instant time = Instant.ofEpochSecond(Json.num(s, "time", 0));
                if (score < minPoints || time.isBefore(since) || !Text.isAboutAi(title, null)) continue;
                String discussion = "https://news.ycombinator.com/item?id=" + Json.num(s, "id", 0);
                String url = Json.str(s, "url");
                Item it = base(cfg);
                it.sourceId = id;
                it.sourceName = name;
                it.title = title;
                it.url = url == null || url.isBlank() ? discussion : url;
                it.discussionUrl = discussion;
                it.publishedAt = time;
                it.points = score;
                it.rawText = Text.cleanHtml(Json.str(s, "text"));
                items.add(it);
            }
            ok(id, name, "hackernews", futures.size(), items.size());
        } catch (Exception ex) {
            fail(id, name, "hackernews", ex);
        } finally {
            pool.shutdownNow();
        }
        return items;
    }

    // ---------- helpers ----------

    private static Item base(Map<String, Object> cfg) {
        Item it = new Item();
        it.sourceId = Json.str(cfg, "id");
        it.sourceName = Json.str(cfg, "name");
        it.category = Json.str(cfg, "category");
        it.sourceWeight = (int) Json.num(cfg, "weight", 3);
        return it;
    }

    private void ok(String id, String name, String type, int seen, int kept) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("type", type);
        m.put("ok", true);
        m.put("entriesRead", seen);
        m.put("newAiItems", kept);
        m.put("checkedAt", Instant.now().toString());
        synchronized (status) { status.add(m); }
        System.out.printf("  ok    %-28s read %3d, kept %3d%n", name, seen, kept);
    }

    private void fail(String id, String name, String type, Exception ex) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("type", type);
        m.put("ok", false);
        String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        m.put("error", msg.length() > 160 ? msg.substring(0, 160) : msg);
        m.put("checkedAt", Instant.now().toString());
        synchronized (status) { status.add(m); }
        System.out.printf("  FAIL  %-28s %s%n", name, m.get("error"));
    }
}
