package news;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Merges duplicates and ranks items. */
public final class Curate {

    private Curate() {}

    /**
     * Merges items that point to the same URL or tell the same story (similar titles).
     * The item from the most important source is kept; the others become "also covered by".
     */
    public static List<Item> merge(List<Item> items) {
        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingInt((Item i) -> -i.sourceWeight)
                .thenComparing(i -> i.publishedAt));
        List<Item> kept = new ArrayList<>();
        List<Set<String>> keptTokens = new ArrayList<>();
        Map<String, Item> byId = new LinkedHashMap<>();
        for (Item it : sorted) {
            it.id = Text.idFor(it.url);
            Item sameUrl = byId.get(it.id);
            if (sameUrl != null) {
                sameUrl.points = Math.max(sameUrl.points, it.points);
                if (sameUrl.discussionUrl == null) sameUrl.discussionUrl = it.discussionUrl;
                continue;
            }
            Set<String> tokens = Text.titleTokens(it.title);
            Item match = null;
            for (int k = 0; k < kept.size(); k++) {
                if (Text.similarity(tokens, keptTokens.get(k)) >= 0.6) { match = kept.get(k); break; }
            }
            if (match != null) {
                Map<String, Object> also = new LinkedHashMap<>();
                also.put("source", it.sourceName);
                also.put("url", it.url);
                match.alsoCoveredBy.add(also);
                match.points = Math.max(match.points, it.points);
                if (match.discussionUrl == null) match.discussionUrl = it.discussionUrl;
                continue;
            }
            kept.add(it);
            keptTokens.add(tokens);
            byId.put(it.id, it);
        }
        return kept;
    }

    /** Importance score: source weight, how many sites covered it, community points, freshness. */
    public static void score(List<Item> items, Instant now) {
        for (Item it : items) {
            double hoursOld = Math.max(0, Duration.between(it.publishedAt, now).toMinutes() / 60.0);
            double freshness = Math.max(0, 10 - hoursOld / 4.0);
            double coverage = 8.0 * it.alsoCoveredBy.size();
            double community = Math.min(30, it.points / 20.0);
            it.score = it.sourceWeight * 10 + coverage + community + freshness;
        }
    }

    /** Keeps the best items per category so one busy source can't crowd out the rest. */
    public static List<Item> capPerCategory(List<Item> items, Map<String, Integer> caps) {
        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingDouble((Item i) -> -i.score));
        Map<String, Integer> used = new LinkedHashMap<>();
        Map<String, Integer> perSource = new LinkedHashMap<>();
        List<Item> out = new ArrayList<>();
        for (Item it : sorted) {
            int cap = caps.getOrDefault(it.category, 20);
            if (used.getOrDefault(it.category, 0) >= cap) continue;
            if (perSource.getOrDefault(it.sourceId, 0) >= 8) continue;
            used.merge(it.category, 1, Integer::sum);
            perSource.merge(it.sourceId, 1, Integer::sum);
            out.add(it);
        }
        return out;
    }
}
