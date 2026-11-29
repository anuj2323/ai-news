package news;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text helpers: cleaning HTML, AI relevance, topic tags, URL normalisation, title similarity. */
public final class Text {

    private Text() {}

    private static final Pattern TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern INLINE_TAGS = Pattern.compile(
            "(?i)</?(b|i|em|strong|a|span|code|u|small|sup|sub|mark|abbr)\\b[^>]*>");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x?[0-9a-fA-F]+);");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern APPEARED_FIRST = Pattern.compile("(?i)the post .{0,200} appeared first on .*$");
    private static final Pattern MARKDOWN = Pattern.compile("(?m)^#+\\s*|[*_`>|]|!?\\[([^\\]]*)\\]\\([^)]*\\)");

    /** Strips HTML tags and entities and collapses whitespace. */
    public static String cleanHtml(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
        s = INLINE_TAGS.matcher(s).replaceAll("");   // <b>, <a>, <em>... join to the word next to them
        s = TAGS.matcher(s).replaceAll(" ");         // block tags become a space
        s = decodeEntities(s);
        s = APPEARED_FIRST.matcher(s).replaceAll("");
        return SPACES.matcher(s).replaceAll(" ").trim();
    }

    /** Light clean-up of Markdown (GitHub release notes). */
    public static String cleanMarkdown(String md) {
        if (md == null) return "";
        Matcher m = MARKDOWN.matcher(md);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String linkText = m.group(1);
            m.appendReplacement(sb, Matcher.quoteReplacement(linkText != null ? linkText : " "));
        }
        m.appendTail(sb);
        return SPACES.matcher(sb.toString()).replaceAll(" ").trim();
    }

    public static String decodeEntities(String s) {
        Matcher m = NUMERIC_ENTITY.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String code = m.group(1);
            int cp;
            try {
                cp = code.startsWith("x") || code.startsWith("X")
                        ? Integer.parseInt(code.substring(1), 16)
                        : Integer.parseInt(code);
            } catch (NumberFormatException e) {
                cp = ' ';
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(cp))));
        }
        m.appendTail(sb);
        return sb.toString()
                .replace("&nbsp;", " ")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&rsquo;", "'")
                .replace("&lsquo;", "'")
                .replace("&rdquo;", "\"")
                .replace("&ldquo;", "\"")
                .replace("&mdash;", "-")
                .replace("&ndash;", "-")
                .replace("&hellip;", "...")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&");
    }

    /** First words of a text, cut at a sentence end when possible. Used when no AI summary is available. */
    public static String excerpt(String text, int maxWords) {
        if (text == null || text.isBlank()) return "";
        String[] words = text.trim().split("\\s+");
        if (words.length <= maxWords) return text.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < maxWords; i++) {
            if (i > 0) sb.append(' ');
            sb.append(words[i]);
        }
        String cut = sb.toString();
        int lastStop = Math.max(cut.lastIndexOf(". "), cut.lastIndexOf("? "));
        if (lastStop >= cut.length() / 3) return cut.substring(0, lastStop + 1);
        return cut.replaceAll("[,;:]$", "") + "…";
    }

    // ---------- AI relevance ----------

    private static final Pattern AI_TERMS = Pattern.compile(
            "(?i)\\b(ai|a\\.i\\.|artificial intelligence|genai|generative|llms?|large language models?|"
                    + "machine learning|deep learning|neural|gpt[-\\w.]*|chatgpt|openai|anthropic|claude|gemini|"
                    + "llama|mistral|deepseek|qwen|copilot|bedrock|sagemaker|vertex ai|hugging ?face|"
                    + "agents?|agentic|mcp|model context protocol|rag|retrieval-augmented|embeddings?|"
                    + "transformers?|inference|fine-?tun\\w*|diffusion|chatbots?|prompt\\w*|foundation models?|"
                    + "ollama|vllm|langchain|llamaindex|nvidia|gpus?|reasoning models?|multimodal|sarvam|krutrim)\\b");

    /** True when the title mentions an AI term, or the text mentions AI terms at least twice. */
    public static boolean isAboutAi(String title, String text) {
        if (title != null && AI_TERMS.matcher(title).find()) return true;
        if (text == null) return false;
        Matcher m = AI_TERMS.matcher(text);
        int hits = 0;
        while (m.find()) {
            if (++hits >= 2) return true;
        }
        return false;
    }

    // ---------- topics ----------

    private static final String[][] TOPIC_RULES = {
            {"policy", "\\b(regulat\\w*|policy|policies|law|laws|legislation|government|ministry|meity|parliament|eu ai act|copyright|lawsuit|sued|court|ban|safety institute|compliance)\\b"},
            {"agents", "\\b(agents?|agentic|mcp|model context protocol|multi-agent|autonomous|computer use|tool use)\\b"},
            {"coding", "\\b(copilot|claude code|cursor|coding|code review|developers?|ide|intellij|vs ?code|programming|sdk|api|github|open[- ]source|release|cli)\\b"},
            {"cloud", "\\b(aws|amazon|azure|google cloud|bedrock|vertex|sagemaker|gpus?|nvidia|data ?cent(er|re)s?|inference|chips?|cloud)\\b"},
            {"business", "\\b(funding|raises|raised|acquir\\w*|acquisition|revenue|valuation|ipo|investors?|market|layoffs?|jobs|hiring|startups?|deal|partnership)\\b"},
            {"research", "\\b(research|paper|study|benchmark|arxiv|scientists?)\\b"},
            {"models", "\\b(models?|llms?|gpt[-\\w.]*|gemini|claude|llama|mistral|deepseek|qwen|reasoning|open[- ]weights?|multimodal)\\b"},
    };

    private static final Pattern[] TOPIC_PATTERNS;
    static {
        TOPIC_PATTERNS = new Pattern[TOPIC_RULES.length];
        for (int i = 0; i < TOPIC_RULES.length; i++) {
            TOPIC_PATTERNS[i] = Pattern.compile("(?i)" + TOPIC_RULES[i][1]);
        }
    }

    public static final Set<String> TOPICS = Set.of(
            "agents", "coding", "models", "cloud", "policy", "business", "research", "general");

    /** Picks a topic from the title first, then from the text. */
    public static String topicFor(String title, String text) {
        String t = title == null ? "" : title;
        for (int i = 0; i < TOPIC_PATTERNS.length; i++) {
            if (TOPIC_PATTERNS[i].matcher(t).find()) return TOPIC_RULES[i][0];
        }
        String body = text == null ? "" : text;
        for (int i = 0; i < TOPIC_PATTERNS.length; i++) {
            if (TOPIC_PATTERNS[i].matcher(body).find()) return TOPIC_RULES[i][0];
        }
        return "general";
    }

    // ---------- URLs and ids ----------

    public static String normaliseUrl(String url) {
        if (url == null) return "";
        try {
            URI u = URI.create(url.trim());
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
            String path = u.getPath() == null ? "" : u.getPath().replaceAll("/+$", "");
            String query = u.getQuery();
            StringBuilder q = new StringBuilder();
            if (query != null) {
                for (String part : query.split("&")) {
                    String lower = part.toLowerCase(Locale.ROOT);
                    if (lower.startsWith("utm_") || lower.startsWith("ref=") || lower.startsWith("source=")) continue;
                    if (q.length() > 0) q.append('&');
                    q.append(part);
                }
            }
            return host + path + (q.length() > 0 ? "?" + q : "");
        } catch (IllegalArgumentException e) {
            return url.trim().toLowerCase(Locale.ROOT);
        }
    }

    public static String idFor(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(normaliseUrl(url).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(String.format("%02x", hash[i]));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(url.hashCode());
        }
    }

    // ---------- title similarity, for merging the same story from different sites ----------

    private static final Set<String> STOP = new HashSet<>(Set.of(
            "the", "and", "for", "with", "from", "into", "that", "this", "its", "are", "was", "will",
            "new", "now", "how", "why", "what", "you", "your", "can", "has", "have", "after", "over",
            "says", "said", "about", "out", "more", "than", "their", "they", "our", "all", "not"));

    public static Set<String> titleTokens(String title) {
        Set<String> out = new LinkedHashSet<>();
        if (title == null) return out;
        for (String w : title.toLowerCase(Locale.ROOT).split("[^a-z0-9.]+")) {
            String t = w.replaceAll("^\\.+|\\.+$", "");
            if (t.length() >= 3 && !STOP.contains(t)) out.add(t);
        }
        return out;
    }

    public static double similarity(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int common = 0;
        for (String x : a) if (b.contains(x)) common++;
        return (double) common / (a.size() + b.size() - common);
    }
}
