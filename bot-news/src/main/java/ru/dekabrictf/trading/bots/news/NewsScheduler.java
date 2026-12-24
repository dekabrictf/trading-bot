package ru.dekabrictf.trading.bots.news;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.time.Countdown;
import ru.dekabrictf.trading.api.time.TimeUtil;
import ru.dekabrictf.trading.bots.news.dao.UserSettingsDao;
import ru.dekabrictf.trading.bots.news.entity.UserSettings;
import ru.dekabrictf.trading.api.model.NewsItem;

@Slf4j
public class NewsScheduler {

    private final CachedForexFactoryParser parser;
    private final MessageSender sender;
    @lombok.NonNull
    private final LangConfig lang;
    private final NewsService newsService;
    private final UserSettingsDao userSettingsDao;
    private final Set<String> highImportancePairs;
    private final Set<String> sentNewsKeys = ConcurrentHashMap.newKeySet();
    private final Set<String> sentUpcomingKeys = ConcurrentHashMap.newKeySet();

    public NewsScheduler(CachedForexFactoryParser parser, MessageSender sender, LangConfig lang,
                         NewsService newsService, UserSettingsDao userSettingsDao, Set<String> highImportancePairs) {
        this.parser = parser;
        this.sender = sender;
        this.lang = lang;
        this.newsService = newsService;
        this.userSettingsDao = userSettingsDao;
        this.highImportancePairs = highImportancePairs;
    }

    public void checkHighImportanceNews() {
        try {
            List<NewsItem> news = parser.getNews();
            LocalDateTime now = TimeUtil.nowMoscow();

            for (NewsItem item : news) {
                if (item.getImportanceEnum() != Importance.HIGH) continue;
                if (!matchesGlobalPairs(item.getCurrency())) continue;
                if (item.getEventTime().isBefore(now.minusMinutes(10))) continue;
                if (item.getEventTime().isAfter(now.plusMinutes(1))) continue;

                String key = item.getCurrency() + "|" + item.getTitle() + "|" + item.getEventTime();
                if (!sentNewsKeys.add(key)) continue;

                sendAlert(item);
            }

            if (sentNewsKeys.size() > 500) sentNewsKeys.clear();
        } catch (IOException e) {
            log.error("Error in NewsScheduler: {}", e.getMessage());
        }
    }

    public void checkUpcomingHighNews(int alertMinutesBefore) {
        try {
            List<NewsItem> news = parser.getNews();
            LocalDateTime now = TimeUtil.nowMoscow();
            LocalDateTime windowStart = now.plusMinutes(alertMinutesBefore - 1L);
            LocalDateTime windowEnd = now.plusMinutes(alertMinutesBefore + 1L);

            for (NewsItem item : news) {
                if (item.getImportanceEnum() != Importance.HIGH) continue;
                if (!matchesGlobalPairs(item.getCurrency())) continue;
                if (item.getEventTime().isBefore(windowStart)) continue;
                if (item.getEventTime().isAfter(windowEnd)) continue;

                String key = item.getCurrency() + "|" + item.getTitle() + "|" + item.getEventTime();
                if (!sentUpcomingKeys.add(key)) continue;

                sendAlert(item);
                log.info("Upcoming alert sent for {} at {}", item.getTitle(), item.getEventTime());
            }

            if (sentUpcomingKeys.size() > 500) sentUpcomingKeys.clear();
        } catch (IOException e) {
            log.error("Error in checkUpcomingHighNews: {}", e.getMessage());
        }
    }

    public void checkTradingSessions() {
        try {
            List<UserSettings> allUsers = userSettingsDao.findAll();
            for (UserSettings settings : allUsers) {
                if (settings.isUserEnabled() && settings.isNotificationsEnabled()) {
                    try {
                        newsService.checkTradingSession(settings.getChatId());
                    } catch (Exception e) {
                        log.warn("Error checking session for user {}: {}", settings.getChatId(), e.getMessage());
                    }
                }
            }
        } catch (SQLException e) {
            log.error("Error loading users from DB: {}", e.getMessage(), e);
        }
    }

    private boolean matchesGlobalPairs(String newsCurrency) {
        if (newsCurrency == null) return false;
        String effective = "XAU".equalsIgnoreCase(newsCurrency) ? "GOLD" : newsCurrency;
        for (String pair : highImportancePairs) {
            for (String part : pair.split("/")) {
                if (part.trim().equalsIgnoreCase(effective)) return true;
            }
        }
        return false;
    }

    private void sendAlert(NewsItem item) {
        Map<String, String> msgs = lang.getMessages();
        Map<String, String> emojis = lang.getEmojis();

        String time = TimeUtil.formatTime(item.getEventTime());
        String countdown = Countdown.from(item.getEventTime()).format(msgs);
        String labelTime = msgs.getOrDefault("label_time", "Time:");
        String labelForecast = msgs.getOrDefault("label_forecast", "Forecast:");
        String labelActual = msgs.getOrDefault("label_actual", "Actual:");
        String alertTitle = msgs.getOrDefault("alert_title", "IMPORTANT NEWS");
        String emojiCurrency = emojis.getOrDefault("currency", "C");

        StringBuilder sb = new StringBuilder();
        sb.append(alertTitle).append("\n\n");
        sb.append(emojiCurrency).append(" <b>").append(item.getCurrency()).append("</b> - ")
                .append(escapeHtml(item.getTitle())).append("\n");
        sb.append(labelTime).append(" ").append(time);

        if (item.getEventTime().isAfter(TimeUtil.nowMoscow())) {
            sb.append(" (").append(countdown).append(")");
        }

        if (item.getForecast() != null) {
            sb.append("\n").append(labelForecast).append(" ").append(escapeHtml(item.getForecast()));
        }

        if (item.getActual() != null) {
            sb.append("\n").append(labelActual).append(" ").append(escapeHtml(item.getActual()));
        }

        String message = sb.toString();

        try {
            List<UserSettings> allUsers = userSettingsDao.findAll();
            for (UserSettings settings : allUsers) {
                if (!settings.isUserEnabled() || !settings.isNotificationsEnabled()) continue;

                // Персональный фильтр: слать только если валюта новости есть в парах юзера
                List<String> userPairs = newsService.getTradingPairs(settings.getChatId());
                if (!newsService.matchesPairs(item.getCurrency(), userPairs)) continue;

                try {
                    sender.sendHtml(settings.getChatId(), message);
                } catch (Exception e) {
                    log.warn("Failed to send alert to user {}: {}", settings.getChatId(), e.getMessage());
                }
            }
        } catch (SQLException e) {
            log.error("Error loading users for alert: {}", e.getMessage(), e);
        }

        log.info("Alert sent: {} {}", item.getCurrency(), item.getTitle());
    }

    private String escapeHtml(String text) {
        if (text == null) return null;
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");
    }
}