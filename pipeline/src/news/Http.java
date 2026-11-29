package news;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Small HTTP helper: GET and POST with timeouts, a clear User-Agent and one retry. */
public final class Http {

    public static final String USER_AGENT =
            "ai-news-bot/0.1 (+https://github.com/anuj2323/ai-news; daily AI news digest)";

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public String get(String url, Map<String, String> headers) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json, application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                .GET();
        headers.forEach(b::header);
        return send(b.build());
    }

    public String postJson(String url, String body, Map<String, String> headers) throws IOException, InterruptedException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(90))
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(b::header);
        return send(b.build());
    }

    private String send(HttpRequest request) throws IOException, InterruptedException {
        IOException last = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                HttpResponse<String> res = client.send(request, HttpResponse.BodyHandlers.ofString());
                int code = res.statusCode();
                if (code >= 200 && code < 300) return res.body();
                String snippet = res.body() == null ? "" : res.body().substring(0, Math.min(200, res.body().length()));
                last = new IOException("HTTP " + code + " from " + request.uri().getHost() + ": " + snippet);
                if (code != 429 && code < 500) break; // only retry rate limits and server errors
            } catch (IOException e) {
                last = e;
            }
            Thread.sleep(2000L * attempt);
        }
        throw last;
    }
}
