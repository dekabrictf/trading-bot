package ru.dekabrictf.trading.api.http.interceptor;

import java.io.IOException;

import lombok.extern.slf4j.Slf4j;
import okhttp3.Interceptor;
import okhttp3.Response;

/**
 * Автоматический retry на 429 (rate limit) и 5xx (ошибки сервера).
 * Экспоненциальный backoff со случайным джиттером.
 */
@Slf4j
public class RetryInterceptor implements Interceptor {

    private final int maxRetries;

    public RetryInterceptor(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Response intercept(Chain chain) throws IOException {
        IOException lastException = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                Response response = chain.proceed(chain.request());

                // 429 или 5xx — пробуем ещё раз
                if (response.code() == 429 || response.code() >= 500) {
                    if (attempt < maxRetries) {
                        long delay = calculateDelay(attempt);
                        log.warn("⚠️ Retry #" + (attempt + 1) + " после " + response.code()
                                + " через " + delay + "ms");
                        response.close();
                        sleepWithBackoff(delay);
                        continue;
                    }
                }

                return response;

            } catch (IOException e) {
                lastException = e;
                if (attempt < maxRetries) {
                    long delay = calculateDelay(attempt);
                    log.warn("⚠️ Retry #" + (attempt + 1) + " после IOException через " + delay + "ms");
                    sleepWithBackoff(delay);
                }
            }
        }

        throw lastException != null ? lastException : new IOException("Retry исчерпан");
    }

    /**
     * Безопасный сон с обработкой InterruptedException.
     * Если поток прерван — восстанавливаем флаг и выбрасываем IOException,
     * чтобы OkHttp корректно завершил запрос.
     */
    private void sleepWithBackoff(long delayMs) throws IOException {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Retry прерван (thread interrupt)", e);
        }
    }

    private long calculateDelay(int attempt) {
        // Экспоненциальный backoff: 1с, 2с, 4с + случайный джиттер до 500мс
        long baseDelay = (long) Math.pow(2, attempt) * 1000;
        long jitter = (long) (Math.random() * 500);
        return baseDelay + jitter;
    }
}