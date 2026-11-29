package news;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

/**
 * The daily job.
 * 1. Read every source  2. keep new AI items  3. merge duplicates  4. rank
 * 5. summarise  6. write data/days/<date>.json, data/latest.json, data/index.json
 */
public final class Main {

    static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    static final Map<String, Integer> CAPS = Map.of("news", 30, "tools", 25, "trends", 15, "india", 15);

    /** Settings come from environment variables; tests swap this map. */
    static Map<String, String> ENV = System.getenv();

    public static void main(String[] args) throws Exception {
        Path config = Path.of(env("CONFIG", "config/sources.json"));
        Path dataDir = Path.of(env("DATA_DIR", "data"));
        int lookbackHours = Integer.parseInt(env("LOOKBACK_HOURS", "36"));
        int maxAiItems = Integer.parseInt(env("MAX_AI_ITEMS", "100"));
        boolean skipIfDone = Boolean.parseBoolean(env("SKIP_IF_DONE", "false"));

        Instant now = Instant.now();
        LocalDate today = LocalDate.ofInstant(now, IST);
        Path daysDir = dataDir.resolve("days");
        Path dayFile = daysDir.resolve(today + ".json");
        Files.createDirectories(daysDir);
        Files.createDirectories(dataDir.resolve("state"));

        if (skipIfDone && Files.exists(dayFile)) {
            System.out.println("Today's update (" + today + ") already exists. Nothing to do.");
            return;
        }

        Map<String, Object> cfg = Json.parseObject(Files.readString(config));
        Http http = new Http();
        Instant since = now.minus(Duration.ofHours(lookbackHours));
        Sources sources = new Sources(http, ENV.get("GITHUB_TOKEN"), since);

        // 1. Read all sources in parallel.
        System.out.println("Reading sources since " + since + " ...");
        List<Item> raw = readAll(cfg, sources);

        // 2. Drop items already published on an earlier day.
        Path seenFile = dataDir.resolve("state/seen.json");
        Map<String, Object> seen = Files.exists(seenFile) ? Json.parseObject(Files.readString(seenFile)) : new LinkedHashMap<>();
        pruneSeen(seen, today.minusDays(30));

        // 3. Merge duplicates, 4. rank.
        List<Item> merged = Curate.merge(raw);
        Map<String, Item> existing = loadDay(dayFile);
        List<Item> fresh = new ArrayList<>();
        for (Item it : merged) {
            if (seen.containsKey(it.id) && !existing.containsKey(it.id)) continue; // shown on an earlier day
            if (existing.containsKey(it.id)) continue;                              // already in today's file
            fresh.add(it);
        }
        Curate.score(fresh, now);
        fresh = Curate.capPerCategory(fresh, CAPS);
        fresh.sort(Comparator.comparingDouble((Item i) -> -i.score));
        System.out.printf("Read %d items, %d after merging, %d new for today%n", raw.size(), merged.size(), fresh.size());

        // 5. Summarise (AI when configured, otherwise short excerpts).
        Summarizer summarizer = new Summarizer(http,
                env("AI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai"),
                ENV.get("AI_API_KEY"), ENV.get("AI_MODEL"),
                Long.parseLong(env("AI_PAUSE_MS", "4000")));
        List<Item> toSummarise = fresh.subList(0, Math.min(maxAiItems, fresh.size()));
        int aiCount = summarizer.summarise(toSummarise);
        for (Item it : fresh) Summarizer.fallback(it);

        // 6. Combine with anything already published today, then write files.
        List<Item> all = new ArrayList<>(existing.values());
        all.addAll(fresh);
        Curate.score(all, now);
        all.sort(Comparator.comparingDouble((Item i) -> -i.score));

        writeStatus(dataDir, sources.status, now);
        if (all.isEmpty()) {
            System.out.println("No AI items found today; keeping yesterday's page.");
            return;
        }

        for (Item it : fresh) seen.put(it.id, today.toString());
        Files.writeString(seenFile, Json.write(seen));

        Map<String, Object> day = new LinkedHashMap<>();
        day.put("date", today.toString());
        day.put("generatedAt", now.toString());
        day.put("aiSummaries", aiCount > 0 || summarizer.aiEnabled());
        day.put("counts", counts(all));
        day.put("top", topIds(all, 10));
        List<Object> itemJson = new ArrayList<>();
        for (Item it : all) itemJson.add(it.toJson());
        day.put("items", itemJson);
        String dayJson = Json.write(day);
        Files.writeString(dayFile, dayJson);
        Files.writeString(dataDir.resolve("latest.json"), dayJson);
        writeIndex(dataDir, daysDir);
        System.out.println("Wrote " + dayFile + " with " + all.size() + " items.");
    }

    private static List<Item> readAll(Map<String, Object> cfg, Sources sources) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<List<Item>>> jobs = new ArrayList<>();
        for (Map<String, Object> feed : list(cfg, "feeds")) {
            if (Json.bool(feed, "enabled", true)) jobs.add(pool.submit(() -> sources.readFeed(feed)));
        }
        for (Map<String, Object> repo : list(cfg, "githubReleases")) {
            jobs.add(pool.submit(() -> sources.readGithubRelease(repo)));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> hn = (Map<String, Object>) cfg.get("hackerNews");
        if (hn != null && Json.bool(hn, "enabled", true)) jobs.add(pool.submit(() -> sources.readHackerNews(hn)));
        List<Item> out = new ArrayList<>();
        for (Future<List<Item>> f : jobs) out.addAll(f.get());
        pool.shutdown();
        return out;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> cfg, String key) {
        Object v = cfg.get(key);
        List<Map<String, Object>> out = new ArrayList<>();
        if (v instanceof List<?> l) for (Object o : l) out.add((Map<String, Object>) o);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Item> loadDay(Path dayFile) throws Exception {
        Map<String, Item> out = new LinkedHashMap<>();
        if (!Files.exists(dayFile)) return out;
        Map<String, Object> day = Json.parseObject(Files.readString(dayFile));
        for (Object o : (List<Object>) day.get("items")) {
            Item it = Item.fromJson((Map<String, Object>) o);
            out.put(it.id, it);
        }
        return out;
    }

    private static void pruneSeen(Map<String, Object> seen, LocalDate oldest) {
        seen.entrySet().removeIf(e -> {
            try { return LocalDate.parse(String.valueOf(e.getValue())).isBefore(oldest); }
            catch (Exception ex) { return true; }
        });
    }

    private static Map<String, Object> counts(List<Item> items) {
        Map<String, Object> c = new LinkedHashMap<>();
        for (String cat : List.of("news", "tools", "trends", "india")) {
            c.put(cat, items.stream().filter(i -> cat.equals(i.category)).count());
        }
        return c;
    }

    /** Top stories across sections, at most 4 from any one section. */
    static List<Object> topIds(List<Item> sortedByScore, int n) {
        List<Object> ids = new ArrayList<>();
        Map<String, Integer> perCat = new LinkedHashMap<>();
        for (Item it : sortedByScore) {
            if (ids.size() >= n) break;
            if (perCat.getOrDefault(it.category, 0) >= 4) continue;
            perCat.merge(it.category, 1, Integer::sum);
            ids.add(it.id);
        }
        return ids;
    }

    private static void writeIndex(Path dataDir, Path daysDir) throws Exception {
        List<String> days = new ArrayList<>();
        try (Stream<Path> s = Files.list(daysDir)) {
            s.map(p -> p.getFileName().toString())
                    .filter(n -> n.matches("\\d{4}-\\d{2}-\\d{2}\\.json"))
                    .map(n -> n.substring(0, 10))
                    .forEach(days::add);
        }
        days.sort(Comparator.reverseOrder());
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("days", new ArrayList<Object>(days));
        Files.writeString(dataDir.resolve("index.json"), Json.write(index));
    }

    private static void writeStatus(Path dataDir, List<Map<String, Object>> status, Instant now) throws Exception {
        List<Map<String, Object>> sorted = new ArrayList<>(status);
        sorted.sort(Comparator.comparing(m -> String.valueOf(m.get("name"))));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("checkedAt", now.toString());
        out.put("sources", new ArrayList<Object>(sorted));
        Files.writeString(dataDir.resolve("sources-status.json"), Json.write(out));
        long failed = sorted.stream().filter(m -> !Boolean.TRUE.equals(m.get("ok"))).count();
        System.out.println("Sources: " + (sorted.size() - failed) + " ok, " + failed + " failed");
    }

    private static String env(String key, String fallback) {
        String v = ENV.get(key);
        return v == null || v.isBlank() ? fallback : v;
    }
}
