package ru.dekabrictf.trading.api.proxy;

import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.time.Duration;

@Slf4j
public class CheckHostConnectivityChecker implements ConnectivityChecker {

    private static final String TELEGRAM_API = "https://api.telegram.org";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final OkHttpClient httpClient;

    public CheckHostConnectivityChecker() {
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(TIMEOUT)
            .readTimeout(TIMEOUT)
            .build();
    }

    @Override
    public boolean isDirectlyReachable() {
        Request request = new Request.Builder()
            .url(TELEGRAM_API)
            .head()
            .build();

        try (Response response = httpClient.newCall(request).execute()) {
            log.info("Direct ping to Telegram OK (HTTP {}), no proxy needed", response.code());
            return true;
        } catch (IOException e) {
            log.warn("Direct ping to Telegram failed ({}), proxy will be used if configured", e.getMessage());
            return false;
        }
    }
}