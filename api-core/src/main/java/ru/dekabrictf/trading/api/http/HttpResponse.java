package ru.dekabrictf.trading.api.http;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class HttpResponse {

    private final int statusCode;
    private final String body;
    private final Map<String, List<String>> headers;
    private final long responseTimeMs;
    private final boolean successful;

    private HttpResponse(int statusCode, String body, Map<String, List<String>> headers,
                         long responseTimeMs) {
        this.statusCode = statusCode;
        this.body = body;
        this.headers = headers != null ? headers : Collections.emptyMap();
        this.responseTimeMs = responseTimeMs;
        this.successful = statusCode >= 200 && statusCode < 300;
    }

    public static HttpResponse of(int statusCode, String body, Map<String, List<String>> headers,
                                  long responseTimeMs) {
        return new HttpResponse(statusCode, body, headers, responseTimeMs);
    }

    public int getStatusCode() { return statusCode; }
    public String getBody() { return body; }
    public Map<String, List<String>> getHeaders() { return Collections.unmodifiableMap(headers); }
    public long getResponseTimeMs() { return responseTimeMs; }
    public boolean isSuccessful() { return successful; }

    public String getHeader(String name) {
        List<String> values = headers.get(name.toLowerCase());
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }

    public String toString() {
        return "HttpResponse{status=" + statusCode + ", time=" + responseTimeMs + "ms, " +
               "body=" + (body != null ? body.length() : 0) + " chars}";
    }
}