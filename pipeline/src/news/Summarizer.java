package news;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the short summary, "why it matters" line and topic for each item.
 *
 * With AI_API_KEY and AI_MODEL set, it calls any OpenAI-compatible chat API
 * (the Gemini API's OpenAI-compatible endpoint, or Ollama locally at http://localhost:11434/v1).
 * Without them it falls back to a short excerpt from the source and a keyword-based topic,
 * so the site always builds.
 */
public final class Summarizer {

    private static final int BATCH = 10;

    private final Http http;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final long pauseMillis;

    public Summarizer(Http http, String baseUrl, String apiKey, String model, long pauseMillis) {
        this.http = http;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.model = model;
        this.pauseMillis = pauseMillis;
    }

    public boolean aiEnabled() {
        return !baseUrl.isBlank() && model != null && !model.isBlank()
                && (apiKey != null && !apiKey.isBlank() || baseUrl.contains("localhost"));
    }

    /** Fills summary, whyItMatters and topic. Returns how many items got an AI summary. */
    public int summarise(List<Item> items) {
        for (Item it : items) fallback(it);
        if (!aiEnabled()) {
            System.out.println("AI summaries: off (set AI_API_KEY and AI_MODEL to turn them on)");
            return 0;
        }
        int done = 0;
        for (int start = 0; start < items.size(); start += BATCH) {
            List<Item> batch = items.subList(start, Math.min(items.size(), start + BATCH));
            try {
                done += summariseBatch(batch);
            } catch (Exception e) {
                System.out.println("  AI batch failed, keeping excerpts: " + e.getMessage());
            }
            if (start + BATCH < items.size()) {
                try { Thread.sleep(pauseMillis); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
            }
        }
        System.out.println("AI summaries: " + done + " of " + items.size());
        return done;
    }

    static void fallback(Item it) {
        if (it.summary == null || it.summary.isBlank()) it.summary = Text.excerpt(it.rawText, 40);
        if (it.topic == null || it.topic.isBlank()) it.topic = Text.topicFor(it.title, it.rawText);
    }

    private int summariseBatch(List<Item> batch) throws Exception {
        List<Object> input = new ArrayList<>();
        for (Item it : batch) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", it.id);
            m.put("title", it.title);
            m.put("source", it.sourceName);
            String text = it.rawText == null ? "" : it.rawText;
            m.put("text", text.length() > 900 ? text.substring(0, 900) : text);
            input.add(m);
        }

        String system = String.join("\n",
                "You write a daily AI news digest for software developers and engineering leads.",
                "For each item, return:",
                "- summary: 2 short sentences, at most 45 words, in your own words. Never copy sentences from the text. Plain language, no hype, no emojis.",
                "- why: one line, at most 20 words, on why it matters to developers or tech leads. If nothing useful to say, return an empty string.",
                "- topic: exactly one of agents, coding, models, cloud, policy, business, research, general.",
                "Use only facts in the given title and text. Do not invent numbers, dates or names.",
                "Reply with only a JSON array: [{\"id\":\"...\",\"summary\":\"...\",\"why\":\"...\",\"topic\":\"...\"}]");

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("model", model);
        req.put("temperature", 0.2);
        List<Object> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", system));
        messages.add(Map.of("role", "user", "content", Json.write(input)));
        req.put("messages", messages);

        Map<String, String> headers = new LinkedHashMap<>();
        if (apiKey != null && !apiKey.isBlank()) headers.put("Authorization", "Bearer " + apiKey);
        String body = http.postJson(baseUrl + "/chat/completions", Json.write(req), headers);

        String content = extractContent(body);
        List<Object> results = Json.parseArray(jsonArrayIn(content));
        Map<String, Item> byId = new LinkedHashMap<>();
        for (Item it : batch) byId.put(it.id, it);
        int done = 0;
        for (Object o : results) {
            if (!(o instanceof Map<?, ?> raw)) continue;
            @SuppressWarnings("unchecked")
            Map<String, Object> r = (Map<String, Object>) raw;
            Item it = byId.get(Json.str(r, "id"));
            if (it == null) continue;
            String summary = Json.str(r, "summary");
            if (summary != null && !summary.isBlank()) { it.summary = summary.trim(); done++; }
            String why = Json.str(r, "why");
            if (why != null) it.whyItMatters = why.trim();
            String topic = Json.str(r, "topic");
            if (topic != null && Text.TOPICS.contains(topic.trim())) it.topic = topic.trim();
        }
        return done;
    }

    @SuppressWarnings("unchecked")
    static String extractContent(String responseBody) {
        Map<String, Object> res = Json.parseObject(responseBody);
        List<Object> choices = (List<Object>) res.get("choices");
        Map<String, Object> first = (Map<String, Object>) choices.get(0);
        Map<String, Object> message = (Map<String, Object>) first.get("message");
        return Json.str(message, "content");
    }

    /** Models sometimes wrap JSON in ```json fences; take the outermost array. */
    static String jsonArrayIn(String content) {
        int a = content.indexOf('[');
        int b = content.lastIndexOf(']');
        if (a < 0 || b <= a) throw new IllegalArgumentException("No JSON array in model reply");
        return content.substring(a, b + 1);
    }
}
