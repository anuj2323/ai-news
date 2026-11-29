package news;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Self-contained tests (no JUnit needed): unit checks plus an end-to-end run against
 * a local HTTP server that serves sample feeds and a fake OpenAI-compatible AI endpoint.
 * Run: java -cp build news.SelfTest
 */
public final class SelfTest {

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        jsonRoundTrip();
        textHelpers();
        feedParsing();
        mergingAndRanking();
        modelReplyParsing();
        endToEnd(args.length > 0 ? Path.of(args[0]) : null);
        System.out.println("All " + passed + " checks passed.");
    }

    static void check(boolean cond, String what) {
        if (!cond) throw new AssertionError("FAILED: " + what);
        passed++;
    }

    static void jsonRoundTrip() {
        String src = "{\"a\":1,\"b\":[true,null,\"x\\\"y\\u00e9\"],\"c\":{\"d\":2.5}}";
        Map<String, Object> m = Json.parseObject(src);
        check(Long.valueOf(1).equals(m.get("a")), "json number");
        check(((List<?>) m.get("b")).get(2).equals("x\"yé"), "json escapes");
        Map<String, Object> again = Json.parseObject(Json.write(m));
        check(again.equals(m), "json round trip");
    }

    static void textHelpers() {
        check(Text.cleanHtml("<p>Hello &amp; <b>world</b>&#8217;s</p>").equals("Hello & world’s"), "clean html");
        check(Text.isAboutAi("OpenAI ships a new model", ""), "ai title");
        check(!Text.isAboutAi("Quarterly earnings beat estimates", "Revenue grew 5%."), "non-ai");
        check(Text.isAboutAi("New database release", "Adds vector embeddings for RAG apps."), "ai body twice");
        check(Text.topicFor("New EU AI Act rules for chatbots", "").equals("policy"), "topic policy");
        check(Text.topicFor("Building agents with MCP", "").equals("agents"), "topic agents");
        check(Text.topicFor("Claude Code adds hooks", "").equals("coding"), "topic coding");
        check(Text.normaliseUrl("https://www.Example.com/a/?utm_source=x&id=2").equals("example.com/a?id=2"), "normalise url");
        check(Text.excerpt("One two three. Four five six seven eight", 6).equals("One two three."), "excerpt sentence");
    }

    static void feedParsing() throws Exception {
        Instant t = Instant.now().minus(2, ChronoUnit.HOURS);
        List<Feeds.Entry> rss = Feeds.parse(rss(t));
        check(rss.size() == 3, "rss entries: " + rss.size());
        check(rss.get(0).title().equals("OpenAI launches GPT-6 for developers"), "rss title");
        check(rss.get(0).text().startsWith("The new model"), "rss text cleaned");
        List<Feeds.Entry> atom = Feeds.parse(atom(t));
        check(atom.size() == 2, "atom entries");
        check(atom.get(0).url().equals("https://atom.example/agents"), "atom alternate link");
        check(Feeds.parseDate("Tue, 3 Nov 2026 10:00:00 GMT") != null, "rfc822 date");
        check(Feeds.parseDate("2026-11-03T10:00:00+05:30") != null, "iso date");
        check(Feeds.parseDate("not a date") == null, "bad date");
    }

    static void mergingAndRanking() {
        Item a = item("OpenAI launches GPT-6 for developers", "https://openai.example/gpt6", 5);
        Item b = item("OpenAI launches GPT-6 model for developers today", "https://news.example/gpt6", 3);
        Item c = item("Ollama 1.0 released", "https://github.com/ollama/ollama/releases/1.0", 4);
        List<Item> merged = Curate.merge(List.of(b, a, c));
        check(merged.size() == 2, "merge same story");
        Item gpt = merged.stream().filter(i -> i.url.contains("openai.example")).findFirst().orElseThrow();
        check(gpt.alsoCoveredBy.size() == 1, "also covered by");
        Curate.score(merged, Instant.now());
        check(gpt.score > c.score, "coverage raises score");
    }

    static void modelReplyParsing() {
        String body = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"```json\\n[{\\\"id\\\":\\\"x\\\"}]\\n```\"}}]}";
        String content = Summarizer.extractContent(body);
        check(Summarizer.jsonArrayIn(content).equals("[{\"id\":\"x\"}]"), "strip code fences");
    }

    /** Runs the real Main against local sample feeds and a fake AI endpoint. */
    static void endToEnd(Path keepOutputIn) throws Exception {
        Instant t = Instant.now().minus(2, ChronoUnit.HOURS);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/rss.xml", ex -> respond(ex, rss(t), "application/rss+xml"));
        server.createContext("/atom.xml", ex -> respond(ex, atom(t), "application/atom+xml"));
        server.createContext("/broken.xml", ex -> respond(ex, "<rss><channel><item>", "application/xml"));
        server.createContext("/v1/chat/completions", ex -> {
            String req = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            respond(ex, fakeAiReply(req), "application/json");
        });
        server.start();
        int port = server.getAddress().getPort();
        Path dir = Files.createTempDirectory("ainews-test");
        try {
            String cfg = "{\"feeds\":["
                    + "{\"id\":\"lab\",\"name\":\"Lab blog\",\"url\":\"http://127.0.0.1:" + port + "/rss.xml\",\"category\":\"news\",\"weight\":5,\"aiOnly\":false},"
                    + "{\"id\":\"atomsite\",\"name\":\"Atom site\",\"url\":\"http://127.0.0.1:" + port + "/atom.xml\",\"category\":\"tools\",\"weight\":3,\"aiOnly\":true},"
                    + "{\"id\":\"broken\",\"name\":\"Broken feed\",\"url\":\"http://127.0.0.1:" + port + "/broken.xml\",\"category\":\"india\",\"weight\":3}"
                    + "],\"githubReleases\":[],\"hackerNews\":{\"enabled\":false}}";
            Path cfgFile = dir.resolve("sources.json");
            Files.writeString(cfgFile, cfg);
            Map<String, String> env = new HashMap<>();
            env.put("CONFIG", cfgFile.toString());
            env.put("DATA_DIR", dir.resolve("data").toString());
            env.put("AI_BASE_URL", "http://localhost:" + port + "/v1");
            env.put("AI_MODEL", "fake-model");
            env.put("AI_PAUSE_MS", "0");
            Main.ENV = env;
            Main.main(new String[0]);

            Path data = dir.resolve("data");
            Map<String, Object> latest = Json.parseObject(Files.readString(data.resolve("latest.json")));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) latest.get("items");
            // RSS: 1 AI item (the off-topic one is dropped, the old one is outside the window)
            // Atom: 2 items, one of which is the same GPT-6 story -> merged into the RSS one
            check(items.size() == 2, "e2e item count: " + items.size());
            check(items.get(0).get("alsoCoveredBy").toString().contains("Atom site")
                    || items.get(1).get("alsoCoveredBy").toString().contains("Atom site"), "e2e merged coverage");
            check(items.stream().allMatch(i -> String.valueOf(i.get("summary")).startsWith("AI summary")), "e2e ai summaries");
            check(Boolean.TRUE.equals(latest.get("aiSummaries")), "e2e ai flag");
            Map<String, Object> status = Json.parseObject(Files.readString(data.resolve("sources-status.json")));
            check(status.get("sources").toString().contains("\"ok\"") || ((List<?>) status.get("sources")).size() == 3, "e2e status written");
            check(Files.exists(data.resolve("index.json")), "e2e index");

            // Second run the same day adds nothing new and keeps the file.
            Main.main(new String[0]);
            Map<String, Object> again = Json.parseObject(Files.readString(data.resolve("latest.json")));
            check(((List<?>) again.get("items")).size() == 2, "e2e rerun stable");

            if (keepOutputIn != null) {
                Files.createDirectories(keepOutputIn);
                Files.writeString(keepOutputIn.resolve("latest.json"), Files.readString(data.resolve("latest.json")));
            }
        } finally {
            server.stop(0);
            Main.ENV = System.getenv();
        }
    }

    // ---------- fixtures ----------

    static String rss(Instant t) {
        String d = DateTimeFormatter.RFC_1123_DATE_TIME.format(t.atOffset(ZoneOffset.UTC));
        String old = DateTimeFormatter.RFC_1123_DATE_TIME.format(t.minus(10, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC));
        return "<?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>Lab</title>"
                + "<item><title>OpenAI launches GPT-6 for developers</title><link>https://openai.example/gpt6?utm_source=rss</link>"
                + "<pubDate>" + d + "</pubDate><description><![CDATA[<p>The new model is faster &amp; cheaper for coding tasks.</p>]]></description></item>"
                + "<item><title>Office opening in Pune</title><link>https://lab.example/pune</link><pubDate>" + d + "</pubDate>"
                + "<description>We are opening a new office.</description></item>"
                + "<item><title>Old AI news</title><link>https://lab.example/old</link><pubDate>" + old + "</pubDate>"
                + "<description>Old.</description></item>"
                + "</channel></rss>";
    }

    static String atom(Instant t) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?><feed xmlns=\"http://www.w3.org/2005/Atom\"><title>Atom</title>"
                + "<entry><title>Build agents with MCP in Java</title><link rel=\"alternate\" href=\"https://atom.example/agents\"/>"
                + "<link rel=\"self\" href=\"https://atom.example/self\"/><updated>" + t + "</updated>"
                + "<summary type=\"html\">A hands-on guide to MCP servers.</summary></entry>"
                + "<entry><title>OpenAI launches GPT-6 model for developers today</title><link href=\"https://atom.example/gpt6\"/>"
                + "<published>" + t + "</published><summary>Coverage of the GPT-6 launch.</summary></entry>"
                + "</feed>";
    }

    @SuppressWarnings("unchecked")
    static String fakeAiReply(String requestJson) {
        Map<String, Object> req = Json.parseObject(requestJson);
        List<Object> messages = (List<Object>) req.get("messages");
        String userContent = Json.str((Map<String, Object>) messages.get(1), "content");
        List<Object> input = Json.parseArray(userContent);
        List<Object> out = new ArrayList<>();
        for (Object o : input) {
            Map<String, Object> m = (Map<String, Object>) o;
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", m.get("id"));
            r.put("summary", "AI summary of " + m.get("title"));
            r.put("why", "Useful for developers.");
            r.put("topic", "models");
            out.add(r);
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        message.put("content", "```json\n" + Json.write(out) + "```");
        Map<String, Object> choice = new LinkedHashMap<>();
        choice.put("message", message);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("choices", List.of(choice));
        return Json.write(res);
    }

    static void respond(com.sun.net.httpserver.HttpExchange ex, String body, String type) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", type);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    static Item item(String title, String url, int weight) {
        Item it = new Item();
        it.title = title;
        it.url = url;
        it.sourceWeight = weight;
        it.sourceName = "S" + weight;
        it.sourceId = "s" + weight;
        it.category = "news";
        it.publishedAt = Instant.now().minus(1, ChronoUnit.HOURS);
        return it;
    }
}
