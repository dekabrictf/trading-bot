package ru.dekabrictf.trading.api.http.interceptor;

import java.io.IOException;

import lombok.extern.slf4j.Slf4j;
import okhttp3.Interceptor;
import okhttp3.Response;

@Slf4j
public class RetryInterceptor implements Interceptor {

    private final int maxRetries;
    private final boolean retryNonIdempotent;

    public RetryInterceptor(int maxRetries) {
        this(maxRetries, false);
    }

    public RetryInterceptor(int maxRetries, boolean retryNonIdempotent) {
        this.maxRetries = maxRetries;
        this.retryNonIdempotent = retryNonIdempotent;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        IOException lastException = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                Response response = chain.proceed(chain.request());

                if (response.code() == 429 || response.code() >= 500) {
                    if (attempt < maxRetries && canRetry(chain.request().method())) {
                        long delay = calculateDelay(attempt);
                        log.warn("Retry #{} after {} in {}ms", attempt + 1, response.code(), delay);
                        response.close();
                        sleepWithBackoff(delay);
                        continue;
                    }
                }

                return response;

            } catch (IOException e) {
                lastException = e;
                if (attempt < maxRetries && canRetry(chain.request().method())) {
                    long delay = calculateDelay(attempt);
                    log.warn("Retry #{} after IOException in {}ms", attempt + 1, delay);
                    sleepWithBackoff(delay);
                }
            }
        }

        throw lastException != null ? lastException : new IOException("Retry exhausted");
    }

    private boolean canRetry(String method) {
        if (method == null) return false;
        String upper = method.toUpperCase();
        if ("GET".equals(upper) || "HEAD".equals(upper) || "DELETE".equals(upper)) {
            return true;
        }
        return retryNonIdempotent;
    }

    private void sleepWithBackoff(long delayMs) throws IOException {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Retry interrupted", e);
        }
    }

    private long calculateDelay(int attempt) {
        long baseDelay = (long) Math.pow(2, attempt) * 1000;
        long jitter = (long) (Math.random() * 500);
        return baseDelay + jitter;
    }
}