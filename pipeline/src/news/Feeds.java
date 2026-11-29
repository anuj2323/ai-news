package news;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** Parses RSS 2.0 and Atom feeds into raw entries. */
public final class Feeds {

    private Feeds() {}

    /** One entry as read from a feed, before any filtering. */
    public record Entry(String title, String url, Instant publishedAt, String text) {}

    public static List<Entry> parse(String xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        // Block external entities and DTD fetches (XXE protection).
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        f.setFeature("http://xml.org/sax/features/external-general-entities", false);
        f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        f.setExpandEntityReferences(false);
        f.setNamespaceAware(false);
        DocumentBuilder b = f.newDocumentBuilder();
        b.setErrorHandler(null);
        String cleaned = xml.strip();
        if (cleaned.startsWith("﻿")) cleaned = cleaned.substring(1);
        Document doc = b.parse(new ByteArrayInputStream(cleaned.getBytes(StandardCharsets.UTF_8)));

        List<Entry> out = new ArrayList<>();
        NodeList items = doc.getElementsByTagName("item");        // RSS
        for (int i = 0; i < items.getLength(); i++) {
            Element e = (Element) items.item(i);
            String title = Text.cleanHtml(child(e, "title"));
            String link = child(e, "link").trim();
            if (link.isEmpty()) {
                String guid = child(e, "guid").trim();
                if (guid.startsWith("http")) link = guid;
            }
            String date = firstNonEmpty(child(e, "pubDate"), child(e, "dc:date"), child(e, "published"), child(e, "updated"));
            String text = firstNonEmpty(child(e, "description"), child(e, "content:encoded"));
            add(out, title, link, date, text);
        }
        NodeList entries = doc.getElementsByTagName("entry");     // Atom
        for (int i = 0; i < entries.getLength(); i++) {
            Element e = (Element) entries.item(i);
            String title = Text.cleanHtml(child(e, "title"));
            String link = atomLink(e);
            String date = firstNonEmpty(child(e, "published"), child(e, "updated"));
            String text = firstNonEmpty(child(e, "summary"), child(e, "content"));
            add(out, title, link, date, text);
        }
        return out;
    }

    private static void add(List<Entry> out, String title, String link, String date, String text) {
        if (title.isEmpty() || link.isEmpty()) return;
        Instant when = parseDate(date);
        if (when == null) return; // without a date we can't tell if it's new
        out.add(new Entry(title, link, when, Text.cleanHtml(text)));
    }

    private static String child(Element parent, String tag) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element el && el.getTagName().equalsIgnoreCase(tag)) {
                return el.getTextContent() == null ? "" : el.getTextContent();
            }
        }
        return "";
    }

    private static String atomLink(Element entry) {
        String fallback = "";
        for (Node n = entry.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element el && el.getTagName().equals("link")) {
                String rel = el.getAttribute("rel");
                String href = el.getAttribute("href");
                if (href.isEmpty()) href = el.getTextContent() == null ? "" : el.getTextContent().trim();
                if (rel.isEmpty() || rel.equals("alternate")) return href;
                if (fallback.isEmpty()) fallback = href;
            }
        }
        return fallback;
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v;
        return "";
    }

    private static final DateTimeFormatter[] RFC822_VARIANTS = {
            DateTimeFormatter.RFC_1123_DATE_TIME,
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss zzz", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm zzz", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
    };

    public static Instant parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        try { return OffsetDateTime.parse(s).toInstant(); } catch (DateTimeParseException ignored) {}
        try { return Instant.parse(s); } catch (DateTimeParseException ignored) {}
        for (DateTimeFormatter f : RFC822_VARIANTS) {
            try { return ZonedDateTime.parse(s, f).toInstant(); } catch (DateTimeParseException ignored) {}
        }
        return null;
    }
}
