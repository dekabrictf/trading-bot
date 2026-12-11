package ru.dekabrictf.trading.api.parser;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.database.NewsItem;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
public class CachedForexFactoryParser {

    private final ForexFactoryParser realParser;
    private final long cacheTtlMinutes;

    private List<NewsItem> cachedNews;
    private LocalDateTime cacheTime;
    private final ReentrantLock lock = new ReentrantLock();

    public CachedForexFactoryParser(ForexFactoryParser realParser, long cacheTtlMinutes) {
        this.realParser = realParser;
        this.cacheTtlMinutes = cacheTtlMinutes;
    }

    /**
     * Возвращает новости из кэша, если он свежий.
     * Иначе парсит заново.
     */
    public List<NewsItem> getNews() throws IOException {
        lock.lock();
        try {
            if (cachedNews != null && cacheTime != null
                    && cacheTime.plusMinutes(cacheTtlMinutes).isAfter(LocalDateTime.now())) {
                log.debug("📦 Отдаю из кэша (возраст {} мин)", 
                        java.time.Duration.between(cacheTime, LocalDateTime.now()).toMinutes());
                return cachedNews;
            }

            log.info("🔄 Кэш устарел/пуст, парсим заново...");
            cachedNews = realParser.parse();
            cacheTime = LocalDateTime.now();
            log.info("📦 Кэш обновлён: {} новостей", cachedNews.size());
            return cachedNews;

        } finally {
            lock.unlock();
        }
    }

    /**
     * Принудительно обновить кэш (например, при 429 через минуту).
     */
    public void invalidate() {
        lock.lock();
        try {
            cacheTime = null;
            log.info("🗑 Кэш инвалидирован");
        } finally {
            lock.unlock();
        }
    }
}