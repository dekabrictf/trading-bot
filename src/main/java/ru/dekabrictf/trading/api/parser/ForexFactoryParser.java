package ru.dekabrictf.trading.api.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.http.HttpClient;
import ru.dekabrictf.trading.api.http.HttpRequest;
import ru.dekabrictf.trading.api.http.HttpResponse;
import ru.dekabrictf.trading.api.time.TimeUtil;
import ru.dekabrictf.trading.bots.news.NewsItem;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class ForexFactoryParser {

    private static final String URL = "https://nfs.faireconomy.media/ff_calendar_thisweek.xml";

    private final HttpClient httpClient;

    public ForexFactoryParser(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public List<NewsItem> parse() throws IOException {
        log.info("📰 Начинаю парсинг ForexFactory...");

        HttpRequest request = HttpRequest.builder()
                .url(URL)
                .header("Accept", "application/xml, text/xml, */*")
                .build();

        HttpResponse response = httpClient.execute(request);

        if (!response.isSuccessful()) {
            throw new IOException("ForexFactory вернул код " + response.getStatusCode());
        }

        log.info("✅ Получено {} байт от ForexFactory", response.getBody().length());
        return parseXml(response.getBody());
    }

    private List<NewsItem> parseXml(String xml) {
        List<NewsItem> items = new ArrayList<>();

        try {
            Document doc = Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
            Elements events = doc.select("event");

            for (Element event : events) {
                try {
                    NewsItem item = parseEvent(event);
                    if (item != null) {
                        items.add(item);
                    }
                } catch (Exception e) {
                    log.warn("⚠️ Пропущена новость: {}", e.getMessage());
                }
            }

            log.info("📰 Распарсено {} новостей", items.size());
        } catch (Exception e) {
            log.error("❌ Ошибка парсинга XML: {}", e.getMessage(), e);
        }

        return items;
    }

    private NewsItem parseEvent(Element event) {
        String date = event.select("date").text();
        String time = event.select("time").text();
        String currency = event.select("country").text();
        String title = event.select("title").text();
        String impact = event.select("impact").text();
        String forecast = event.select("forecast").text();
        String actual = event.select("actual").text();
        String previous = event.select("previous").text();

        if (title.isBlank() || currency.isBlank()) {
            return null;
        }

        // Делегируем парсинг даты в TimeUtil — парсер не знает про форматы
        LocalDateTime eventTime = TimeUtil.toMoscowTime(TimeUtil.parseForexFactoryDateTime(date, time));
        if (eventTime == null) {
            log.warn("⚠️ Не удалось распарсить дату: '{} {}' — новость пропущена", date, time);
            return null;
        }

        Importance importance = parseImportance(impact);

        return new NewsItem(
                eventTime,
                currency,
                importance,
                title,
                forecast.isEmpty() ? null : forecast,
                actual.isEmpty() ? null : actual,
                previous.isEmpty() ? null : previous,
                "forexfactory"
        );
    }

    private Importance parseImportance(String impact) {
        if (impact == null) return Importance.LOW;
        return switch (impact.toLowerCase()) {
            case "high" -> Importance.HIGH;
            case "medium" -> Importance.MEDIUM;
            default -> Importance.LOW;
        };
    }
}