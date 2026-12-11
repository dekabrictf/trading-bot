package http;

import java.io.IOException;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.http.HttpClientManager;
import ru.dekabrictf.trading.api.http.HttpMethod;
import ru.dekabrictf.trading.api.http.HttpRequest;
import ru.dekabrictf.trading.api.http.HttpResponse;

@Slf4j
public class HttpTest {

    public static void main(String[] args) throws IOException {
        log.info("Enable test HTTP API...");

        HttpClientManager client = HttpClientManager.builder()
                .maxRetries(2)
                .userAgent("TradingCore-Test/1.0")
                .build();

        HttpRequest request = HttpRequest.builder()
                .url("https://httpbin.org/get")
                .method(HttpMethod.GET)
                .header("Accept", "application/json")
                .query("test", "true")
                .build();

        HttpResponse response = client.execute(request);

        log.info("📥 Статус: " + response.getStatusCode());
        log.info("⏱ Время: " + response.getResponseTimeMs() + "ms");
        log.info("📄 Тело (первые 300 символов): " +
                response.getBody().substring(0, Math.min(300, response.getBody().length())));

        HttpRequest ffRequest = HttpRequest.builder()
                .url("https://www.forexfactory.com/calendar")
                .method(HttpMethod.GET)
                .header("Accept", "text/html")
                .build();

        HttpResponse ffResponse = client.execute(ffRequest);
        log.info("📰 ForexFactory статус: " + ffResponse.getStatusCode() +
                ", размер: " + ffResponse.getBody().length() + " символов");

        client.shutdown();
        log.info(" HTTP-тест завершён");
    }
}