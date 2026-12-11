package ru.dekabrictf.trading.api.http;

import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import ru.dekabrictf.trading.api.enums.ProxyType;
import ru.dekabrictf.trading.api.http.interceptor.LoggingInterceptor;
import ru.dekabrictf.trading.api.http.interceptor.RetryInterceptor;
import ru.dekabrictf.trading.api.http.interceptor.UserAgentInterceptor;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class HttpClientManager implements HttpClient{

    private static volatile HttpClientManager instance;
    private final OkHttpClient primaryClient;      // без прокси
    private final OkHttpClient fallbackClient;     // с прокси
    private final boolean fallbackEnabled;
    private final AtomicBoolean usingFallback = new AtomicBoolean(false);
    

    private HttpClientManager(Builder builder) {
        this.fallbackEnabled = builder.fallbackOn429 && builder.proxyHost != null && !builder.proxyHost.isBlank();

        this.primaryClient = buildClient(builder, null);

        if (fallbackEnabled) {
            Proxy proxy = new Proxy(
                    builder.proxyType == ProxyType.SOCKS5 ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                    new InetSocketAddress(builder.proxyHost, builder.proxyPort));
            this.fallbackClient = buildClient(builder, proxy);
            log.info("🌐 Fallback proxy настроен: {}:{} ({})", builder.proxyHost, builder.proxyPort, builder.proxyType);
        } else {
            this.fallbackClient = null;
        }

        log.info("🌐 HttpClientManager инициализирован (fallbackOn429: {})", fallbackEnabled);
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
                .retryOnConnectionFailure(false)
                .addInterceptor(new UserAgentInterceptor(builder.userAgent))
                .addInterceptor(new LoggingInterceptor())
                .addInterceptor(new RetryInterceptor(builder.maxRetries));

        if (proxy != null) {
            okBuilder.proxy(proxy);
        }

        return okBuilder.build();
    }

    public static HttpClientManager getInstance() {
        if (instance == null) {
            synchronized (HttpClientManager.class) {
                if (instance == null) {
                    instance = new Builder().build();
                }
            }
        }
        return instance;
    }

    public static Builder builder() {
        return new Builder();
    }

    public HttpResponse execute(HttpRequest request) throws IOException {
        OkHttpClient client = usingFallback.get() && fallbackClient != null ? fallbackClient : primaryClient;
        okhttp3.Request okRequest = buildOkRequest(request, client);
        long start = System.currentTimeMillis();

        try (okhttp3.Response response = client.newCall(okRequest).execute()) {
            // Если получили 429 и fallback включен — переключаемся
            if (response.code() == 429 && fallbackEnabled && !usingFallback.get()) {
                log.warn("⚠️ Получен 429, переключаемся на fallback proxy");
                usingFallback.set(true);
                response.close();
                return execute(request); // рекурсивный вызов с fallback клиентом
            }

            // Если запрос успешен и мы на fallback — возвращаемся к основному
            if (response.isSuccessful() && usingFallback.get()) {
                log.info("✅ Запрос успешен, возвращаемся к основному соединению");
                usingFallback.set(false);
            }

            String body = response.body() != null ? response.body().string() : "";
            Map<String, List<String>> headers = response.headers().toMultimap();
            long duration = System.currentTimeMillis() - start;
            return HttpResponse.of(response.code(), body, headers, duration);
        }
    }

    private okhttp3.Request buildOkRequest(HttpRequest request, OkHttpClient client) {
        HttpUrl parsedUrl = HttpUrl.get(request.getUrl());
        if (parsedUrl == null) {
            throw new IllegalArgumentException("Некорректный URL: " + request.getUrl());
        }
        HttpUrl.Builder urlBuilder = parsedUrl.newBuilder();
        request.getQueryParams().forEach(urlBuilder::addQueryParameter);

        RequestBody requestBody = null;
        if (request.getBody() != null) {
            String contentType = request.getHeaders().getOrDefault("Content-Type", "application/json");
            requestBody = RequestBody.create(request.getBody(), MediaType.parse(contentType));
        } else if (needsBody(request.getMethod())) {
            requestBody = RequestBody.create("", MediaType.parse("application/json"));
        }

        okhttp3.Request.Builder reqBuilder = new okhttp3.Request.Builder()
                .url(urlBuilder.build())
                .method(request.getMethod().name(), requestBody);

        request.getHeaders().forEach(reqBuilder::header);
        return reqBuilder.build();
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
        log.info("🌐 HttpClientManager остановлен");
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
        private boolean fallbackOn429 = true; // ← НОВОЕ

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
        public Builder fallbackOn429(boolean v) { this.fallbackOn429 = v; return this; } // ← НОВОЕ

        public HttpClientManager build() {
            HttpClientManager manager = new HttpClientManager(this);
            instance = manager;
            return manager;
        }
    }
}