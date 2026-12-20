package ru.dekabrictf.trading.api.http;

import java.util.HashMap;
import java.util.Map;

/**
 * DTO HTTP-запроса с fluent-билдером.
 * Пример:
 * <pre>
 *   HttpRequest req = HttpRequest.builder()
 *       .url("https://api.example.com/data")
 *       .method(HttpMethod.GET)
 *       .header("Accept", "application/json")
 *       .query("currency", "EURUSD")
 *       .timeoutMs(10_000)
 *       .build();
 * </pre>
 */
public class HttpRequest {

    private final String url;
    private final HttpMethod method;
    private final Map<String, String> headers;
    private final Map<String, String> queryParams;
    private final String body;
    private final int timeoutMs;

    private HttpRequest(String url, HttpMethod method, Map<String, String> headers,
                        Map<String, String> queryParams, String body, int timeoutMs) {
        this.url = url;
        this.method = method;
        this.headers = headers;
        this.queryParams = queryParams;
        this.body = body;
        this.timeoutMs = timeoutMs;
    }

    public static Builder builder() { return new Builder(); }

    public String getUrl() { return url; }
    public HttpMethod getMethod() { return method; }
    public Map<String, String> getHeaders() { return headers; }
    public Map<String, String> getQueryParams() { return queryParams; }
    public String getBody() { return body; }
    public int getTimeoutMs() { return timeoutMs; }

    public static class Builder {
        private String url;
        private HttpMethod method = HttpMethod.GET;
        private final Map<String, String> headers = new HashMap<>();
        private final Map<String, String> queryParams = new HashMap<>();
        private String body;
        private int timeoutMs = 30_000;

        public Builder url(String url) { this.url = url; return this; }
        public Builder method(HttpMethod method) { this.method = method; return this; }
        public Builder header(String name, String value) { this.headers.put(name, value); return this; }
        public Builder query(String key, String value) { this.queryParams.put(key, value); return this; }
        public Builder body(String body) { this.body = body; return this; }
        public Builder timeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; return this; }

        public HttpRequest build() {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("URL обязателен");
            }
            return new HttpRequest(url, method, headers, queryParams, body, timeoutMs);
        }
    }
}