package news;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One news item, as it moves through the pipeline. */
public final class Item {
    public String id;            // short hash of the normalised URL
    public String title;
    public String url;
    public String sourceId;
    public String sourceName;
    public String category;      // news | tools | trends | india
    public String topic;         // agents | coding | models | cloud | policy | business | research | general
    public Instant publishedAt;
    public String rawText = "";  // cleaned text from the source, used only to write the summary
    public String summary = "";
    public String whyItMatters = "";
    public int sourceWeight = 3; // 1..5 from config
    public long points = 0;      // Hacker News points, when known
    public String discussionUrl; // Hacker News discussion link, when known
    public double score;
    public final List<Map<String, Object>> alsoCoveredBy = new ArrayList<>();

    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("url", url);
        m.put("source", sourceName);
        m.put("sourceId", sourceId);
        m.put("category", category);
        m.put("topic", topic);
        m.put("publishedAt", publishedAt.toString());
        m.put("summary", summary);
        m.put("whyItMatters", whyItMatters);
        m.put("score", Math.round(score * 10) / 10.0);
        if (points > 0) m.put("points", points);
        if (discussionUrl != null) m.put("discussionUrl", discussionUrl);
        m.put("alsoCoveredBy", alsoCoveredBy);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Item fromJson(Map<String, Object> m) {
        Item it = new Item();
        it.id = Json.str(m, "id");
        it.title = Json.str(m, "title");
        it.url = Json.str(m, "url");
        it.sourceName = Json.str(m, "source");
        it.sourceId = Json.str(m, "sourceId");
        it.category = Json.str(m, "category");
        it.topic = Json.str(m, "topic");
        it.publishedAt = Instant.parse(Json.str(m, "publishedAt"));
        it.summary = valueOr(Json.str(m, "summary"), "");
        it.whyItMatters = valueOr(Json.str(m, "whyItMatters"), "");
        Object score = m.get("score");
        it.score = score instanceof Number n ? n.doubleValue() : 0;
        it.points = Json.num(m, "points", 0);
        it.discussionUrl = Json.str(m, "discussionUrl");
        Object also = m.get("alsoCoveredBy");
        if (also instanceof List<?> list) {
            for (Object o : list) {
                if (o instanceof Map<?, ?> om) it.alsoCoveredBy.add((Map<String, Object>) om);
            }
        }
        return it;
    }

    private static String valueOr(String v, String fallback) {
        return v == null ? fallback : v;
    }
}
