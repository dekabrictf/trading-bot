package ru.dekabrictf.trading.api.http;

import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import ru.dekabrictf.trading.api.enums.ProxyType;
import ru.dekabrictf.trading.api.http.interceptor.LoggingInterceptor;
import ru.dekabrictf.trading.api.http.interceptor.RetryInterceptor;
import ru.dekabrictf.trading.api.http.interceptor.UserAgentInterceptor;
import ru.dekabrictf.trading.api.proxy.CustomProxySelector;
import ru.dekabrictf.trading.api.proxy.ProxyProvider;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
public class HttpClientManager implements HttpClient {

    private final OkHttpClient primaryClient;
    private final OkHttpClient fallbackClient;
    private final boolean fallbackEnabled;

    private HttpClientManager(Builder builder) {
        this.fallbackEnabled = builder.fallbackOn429
            && builder.proxyHost != null
            && !builder.proxyHost.isBlank();

        this.primaryClient = buildClient(builder, null);

        if (fallbackEnabled) {
            Proxy proxy = new Proxy(
                builder.proxyType == ProxyType.SOCKS5 ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                new InetSocketAddress(builder.proxyHost, builder.proxyPort));
            this.fallbackClient = buildClient(builder, proxy);
            log.info("Fallback proxy configured: {}:{} ({})", builder.proxyHost, builder.proxyPort, builder.proxyType);
        } else {
            this.fallbackClient = null;
        }

        log.info("HttpClientManager initialized (fallbackOn429: {})", fallbackEnabled);
    }

    private OkHttpClient buildClient(Builder builder, Proxy proxy) {
        OkHttpClient.Builder okBuilder = new OkHttpClient.Builder()
            .connectTimeout(builder.connectTimeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(builder.readTimeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(builder.writeTimeoutMs, TimeUnit.MILLISECONDS)
            .connectionPool(new ConnectionPool(
                builder.maxIdleConnections,
                builder.keepAliveDurationMin,
                TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .addInterceptor(new UserAgentInterceptor(builder.userAgent))
            .addInterceptor(new LoggingInterceptor())
            .addInterceptor(new RetryInterceptor(builder.maxRetries));

        if (builder.proxyProvider != null) {
            okBuilder.proxySelector(new CustomProxySelector(builder.proxyProvider));
            log.info("Dynamic proxy selector enabled");
        } else if (proxy != null) {
            okBuilder.proxy(proxy);
        }

        return okBuilder.build();
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public HttpResponse execute(HttpRequest request) throws IOException {
        try {
            return executeWithClient(primaryClient, request);
        } catch (IOException e) {
            if (!fallbackEnabled || fallbackClient == null) {
                throw e;
            }
            log.warn("Primary request failed ({}), trying fallback proxy", e.getMessage());
        }
        return executeWithClient(fallbackClient, request);
    }

    private HttpResponse executeWithClient(OkHttpClient client, HttpRequest request) throws IOException {
        okhttp3.Request okRequest = buildOkRequest(request);
        long start = System.currentTimeMillis();

        try (okhttp3.Response response = client.newCall(okRequest).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            Map<String, List<String>> headers = response.headers().toMultimap();
            long duration = System.currentTimeMillis() - start;
            return HttpResponse.of(response.code(), body, headers, duration);
        }
    }

    private okhttp3.Request buildOkRequest(HttpRequest request) {
        HttpUrl url = HttpUrl.get(request.getUrl());
        if (url == null) {
            throw new IllegalArgumentException("Invalid URL: " + request.getUrl());
        }

        HttpUrl.Builder urlBuilder = url.newBuilder();
        request.getQueryParams().forEach(urlBuilder::addQueryParameter);

        RequestBody body = buildRequestBody(request);

        return new okhttp3.Request.Builder()
            .url(urlBuilder.build())
            .method(request.getMethod().name(), body)
            .build();
    }

    private RequestBody buildRequestBody(HttpRequest request) {
        if (request.getBody() != null) {
            String contentType = request.getHeaders().getOrDefault("Content-Type", "application/json");
            return RequestBody.create(request.getBody(), MediaType.parse(contentType));
        }
        if (needsBody(request.getMethod())) {
            return RequestBody.create("", MediaType.parse("application/json"));
        }
        return null;
    }

    private boolean needsBody(HttpMethod method) {
        return method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH;
    }

    public void shutdown() {
        primaryClient.dispatcher().executorService().shutdown();
        primaryClient.connectionPool().evictAll();
        if (fallbackClient != null) {
            fallbackClient.dispatcher().executorService().shutdown();
            fallbackClient.connectionPool().evictAll();
        }
        log.info("HttpClientManager stopped");
    }

    public static class Builder {
        private int connectTimeoutMs = 10_000;
        private int readTimeoutMs = 30_000;
        private int writeTimeoutMs = 30_000;
        private int maxIdleConnections = 5;
        private int keepAliveDurationMin = 5;
        private int maxRetries = 3;
        private String userAgent = "TradingCore/1.0";
        private String proxyHost;
        private int proxyPort;
        private ProxyType proxyType = ProxyType.HTTP;
        private boolean fallbackOn429 = true;
        private ProxyProvider proxyProvider;

        public Builder connectTimeoutMs(int v) { this.connectTimeoutMs = v; return this; }
        public Builder readTimeoutMs(int v) { this.readTimeoutMs = v; return this; }
        public Builder writeTimeoutMs(int v) { this.writeTimeoutMs = v; return this; }
        public Builder maxIdleConnections(int v) { this.maxIdleConnections = v; return this; }
        public Builder keepAliveDurationMin(int v) { this.keepAliveDurationMin = v; return this; }
        public Builder maxRetries(int v) { this.maxRetries = v; return this; }
        public Builder userAgent(String v) { this.userAgent = v; return this; }
        public Builder proxy(String host, int port, ProxyType type) {
            this.proxyHost = host; this.proxyPort = port; this.proxyType = type; return this;
        }
        public Builder fallbackOn429(boolean v) { this.fallbackOn429 = v; return this; }
        public Builder proxyProvider(ProxyProvider v) { this.proxyProvider = v; return this; }

        public HttpClientManager build() {
            return new HttpClientManager(this);
        }
    }
}