package ru.dekabrictf.trading.bots.news;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.annotation.Schedule;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.NewsItem;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.time.Countdown;
import ru.dekabrictf.trading.api.time.TimeUtil;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class NewsScheduler {

    private final CachedForexFactoryParser parser;
    private final MessageSender sender;
    private final LangConfig lang;
    private final NewsService newsService;
    private final Set<Long> allowedUsers;
    private final Set<String> highImportancePairs;
    private final Set<String> sentNewsKeys = ConcurrentHashMap.newKeySet();

    public NewsScheduler(CachedForexFactoryParser parser, MessageSender sender, LangConfig lang,
                         NewsService newsService, Set<Long> allowedUsers, Set<String> highImportancePairs) {
        this.parser = parser;
        this.sender = sender;
        this.lang = lang;
        this.newsService = newsService;
        this.allowedUsers = allowedUsers;
        this.highImportancePairs = highImportancePairs;
    }

    @Schedule.Task(name = "checkHighImportanceNews", initialDelayMs = 0, periodMs = 900000)
    public void checkHighImportanceNews() {
        try {
            List<NewsItem> news = parser.getNews();
            LocalDateTime now = LocalDateTime.now();

            for (NewsItem item : news) {
                if (item.getImportanceEnum() != Importance.HIGH) continue;
                if (!highImportancePairs.contains(item.getCurrency())) continue;
                if (item.getEventTime().isBefore(now.minusMinutes(10))) continue;

                String key = item.getCurrency() + "|" + item.getTitle() + "|" + item.getEventTime();
                if (!sentNewsKeys.add(key)) continue;

                sendAlert(item);
            }

            if (sentNewsKeys.size() > 500) sentNewsKeys.clear();

        } catch (IOException e) {
            log.error("❌ Ошибка в NewsScheduler: {}", e.getMessage());
        }
    }

    @Schedule.Task(name = "checkTradingSessions", initialDelayMs = 0, periodMs = 60000)
    public void checkTradingSessions() {
        // Проверяем сессию для каждого пользователя
        for (Long userId : allowedUsers) {
            try {
                newsService.checkTradingSession(userId);
            } catch (Exception e) {
                log.warn("⚠️ Ошибка проверки сессии для пользователя {}: {}", userId, e.getMessage());
            }
        }
    }

    private void sendAlert(NewsItem item) {
        Map<String, String> msgs = lang.getMessages();
        Map<String, String> emojis = lang.getEmojis();

        @SuppressWarnings("unused")
		String emoji = emojis.getOrDefault("importance_high", "🔴");
        String time = TimeUtil.formatTime(item.getEventTime());
        String countdown = Countdown.from(item.getEventTime()).format(msgs);
        String labelTime = msgs.getOrDefault("label_time", "🕐");
        String labelForecast = msgs.getOrDefault("label_forecast", "📊 Прогноз:");
        String labelActual = msgs.getOrDefault("label_actual", "✅ Факт:");
        String alertTitle = msgs.getOrDefault("alert_title", "🔴 <b>ВАЖНАЯ НОВОСТЬ</b>");
        String emojiCurrency = emojis.getOrDefault("currency", "💱");

        StringBuilder sb = new StringBuilder();
        sb.append(alertTitle).append("\n\n");
        sb.append(emojiCurrency).append(" <b>").append(item.getCurrency()).append("</b> — ")
          .append(item.getTitle()).append("\n");
        sb.append(labelTime).append(" ").append(time);

        if (item.getEventTime().isAfter(LocalDateTime.now())) {
            sb.append(" (").append(countdown).append(")");
        }
        if (item.getForecast() != null) {
            sb.append("\n").append(labelForecast).append(" ").append(item.getForecast());
        }
        if (item.getActual() != null) {
            sb.append("\n").append(labelActual).append(" ").append(item.getActual());
        }

        String message = sb.toString();
        String sendFailed = msgs.getOrDefault("alert_send_failed", "⚠️ Не удалось отправить юзеру {userId}: {error}");

        for (Long userId : allowedUsers) {
            try {
                sender.sendHtml(userId, message);
            } catch (Exception e) {
                log.warn(sendFailed
                        .replace("{userId}", String.valueOf(userId))
                        .replace("{error}", e.getMessage()));
            }
        }
        log.info("📢 Алерт: {} {}", item.getCurrency(), item.getTitle());
    }
}