package ru.dekabrictf.trading.api.parser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import ru.dekabrictf.trading.api.database.NewsItem;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.http.HttpClient;
import ru.dekabrictf.trading.api.http.HttpRequest;
import ru.dekabrictf.trading.api.http.HttpResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public class ForexFactoryParserTest {

    private ForexFactoryParser parser;
    private HttpClient mockClient;  // ← интерфейс

    @BeforeEach
    public void setUp() {
        mockClient = Mockito.mock(HttpClient.class);  // ← мок интерфейса
        parser = new ForexFactoryParser(mockClient);
    }

    @Test
    public void testParse() throws IOException {
        String mockXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <events>
                    <event>
                        <date>Mon Dec 9</date>
                        <time>10:30am</time>
                        <country>USD</country>
                        <title>Non-Farm Payrolls</title>
                        <impact>High</impact>
                        <forecast>150K</forecast>
                        <actual>200K</actual>
                        <previous>180K</previous>
                    </event>
                    <event>
                        <date>Mon Dec 9</date>
                        <time>2:00pm</time>
                        <country>EUR</country>
                        <title>ECB Interest Rate</title>
                        <impact>Medium</impact>
                        <forecast>4.50%</forecast>
                        <actual></actual>
                        <previous>4.50%</previous>
                    </event>
                    <event>
                        <date>Tue Dec 10</date>
                        <time>9:00am</time>
                        <country>GBP</country>
                        <title>Manufacturing PMI</title>
                        <impact>Low</impact>
                        <forecast>52.0</forecast>
                        <actual></actual>
                        <previous>51.5</previous>
                    </event>
                </events>
                """;

        when(mockClient.execute(any(HttpRequest.class)))
                .thenReturn(HttpResponse.of(200, mockXml, Map.of(), 100));

        List<NewsItem> items = parser.parse();

        assertEquals(3, items.size());

        NewsItem nfp = items.get(0);
        assertEquals("USD", nfp.getCurrency());
        assertEquals("Non-Farm Payrolls", nfp.getTitle());
        assertEquals(Importance.HIGH, nfp.getImportanceEnum());
        assertEquals("150K", nfp.getForecast());
        assertEquals("200K", nfp.getActual());
        assertEquals("180K", nfp.getPrevious());

        NewsItem ecb = items.get(1);
        assertEquals("EUR", ecb.getCurrency());
        assertEquals(Importance.MEDIUM, ecb.getImportanceEnum());
        assertNull(ecb.getActual());

        NewsItem pmi = items.get(2);
        assertEquals("GBP", pmi.getCurrency());
        assertEquals(Importance.LOW, pmi.getImportanceEnum());

        System.out.println("✅ Парсинг работает! Найдено новостей: " + items.size());
    }

    @Test
    public void testParseEmptyXml() throws IOException {
        String emptyXml = "<?xml version=\"1.0\"?><events></events>";

        when(mockClient.execute(any(HttpRequest.class)))
                .thenReturn(HttpResponse.of(200, emptyXml, Map.of(), 50));

        List<NewsItem> items = parser.parse();
        assertEquals(0, items.size());
        System.out.println("✅ Пустой XML обработан корректно");
    }

    @Test
    public void testParseError() throws IOException {
        when(mockClient.execute(any(HttpRequest.class)))
                .thenReturn(HttpResponse.of(500, "Error", Map.of(), 100));

        assertThrows(IOException.class, () -> parser.parse());
        System.out.println("✅ Ошибка 500 обработана корректно");
    }
}