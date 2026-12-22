package ru.dekabrictf.trading.api.parser;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.time.TimeUtil;
import ru.dekabrictf.trading.api.model.NewsItem;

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

    public List<NewsItem> getNews() throws IOException {
        lock.lock();
        try {
            if (cachedNews != null && cacheTime != null
                    && cacheTime.plusMinutes(cacheTtlMinutes).isAfter(TimeUtil.nowMoscow())) {
                log.debug("📦 Отдаю из кэша (возраст {} мин)", 
                        java.time.Duration.between(cacheTime, TimeUtil.nowMoscow()).toMinutes());
                return cachedNews;
            }

            log.info("🔄 Кэш устарел/пуст, парсим заново...");
            cachedNews = realParser.parse();
            cacheTime = TimeUtil.nowMoscow();
            log.info("📦 Кэш обновлён: {} новостей", cachedNews.size());
            return cachedNews;

        } finally {
            lock.unlock();
        }
    }
    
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