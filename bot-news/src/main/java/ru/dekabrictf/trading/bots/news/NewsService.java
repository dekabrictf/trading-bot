package ru.dekabrictf.trading.bots.news;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.model.NewsItem;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.time.Countdown;
import ru.dekabrictf.trading.api.time.DatePeriod;
import ru.dekabrictf.trading.api.time.TimeUtil;
import ru.dekabrictf.trading.bots.news.dao.UserSettingsDao;
import ru.dekabrictf.trading.bots.news.entity.UserSettings;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import javax.sql.DataSource;

@Slf4j
public class NewsService {

    private static final int TELEGRAM_MAX_LENGTH = 4000;

    private final CachedForexFactoryParser parser;
    private final MessageSender sender;
    @Setter
    @lombok.NonNull
    private volatile LangConfig lang;
    private final UserSettingsDao userSettingsDao;

    private final Map<Long, Boolean> sessionStartSent = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> sessionEndSent = new ConcurrentHashMap<>();

    public NewsService(CachedForexFactoryParser parser, MessageSender sender, LangConfig lang, DataSource ds) throws SQLException {
        this.parser = parser;
        this.sender = sender;
        this.lang = lang;
        this.userSettingsDao = new UserSettingsDao(ds);
    }

    public void setTradingSession(long chatId, LocalTime startTime, LocalTime endTime) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null) {
                settings = new UserSettings(chatId);
            }
            settings.setSessionStartTime(startTime.toString());
            settings.setSessionEndTime(endTime.toString());
            userSettingsDao.saveOrUpdate(settings);
            log.info("User {} session updated: {} - {}", chatId, startTime, endTime);
        } catch (SQLException e) {
            log.error("Error saving session for user {}: {}", chatId, e.getMessage(), e);
        }
    }

    public TradingSession getTradingSession(long chatId) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null) return null;
            LocalTime start = LocalTime.parse(settings.getSessionStartTime());
            LocalTime end = LocalTime.parse(settings.getSessionEndTime());
            return new TradingSession(start, end);
        } catch (Exception e) {
            log.error("Error loading session for user {}: {}", chatId, e.getMessage(), e);
            return null;
        }
    }

    public boolean hasTradingSession(long chatId) {
        return getTradingSession(chatId) != null;
    }

    public void checkTradingSession(long chatId) {
        if (!isNotificationsEnabled(chatId) || !isUserEnabled(chatId)) return;

        TradingSession session = getTradingSession(chatId);
        if (session == null) return;

        LocalDateTime now = TimeUtil.nowMoscow();  
        DayOfWeek dayOfWeek = now.getDayOfWeek();
        LocalTime currentTime = now.toLocalTime();

        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            if (!sessionStartSent.getOrDefault(chatId, false)) {
                String weekendMsg = lang.getMessages().getOrDefault("session_weekend", "Weekend today.");
                sender.sendHtml(chatId, weekendMsg);
                sessionStartSent.put(chatId, true);
                sessionEndSent.put(chatId, true);
            }
            return;
        }

        boolean isStartTime = currentTime.getHour() == session.startTime().getHour()
                && currentTime.getMinute() == session.startTime().getMinute();

        if (isStartTime && !sessionStartSent.getOrDefault(chatId, false)) {
            String startMsg = lang.getMessages().getOrDefault("session_start", "Hello, trader!");
            sender.sendHtml(chatId, startMsg);
            sessionStartSent.put(chatId, true);
            sessionEndSent.put(chatId, false);
            log.info("Greeting sent to user {}", chatId);
        }

        boolean isEndTime = currentTime.getHour() == session.endTime().getHour()
                && currentTime.getMinute() == session.endTime().getMinute();

        if (isEndTime && !sessionEndSent.getOrDefault(chatId, false)) {
            String endMsg = lang.getMessages().getOrDefault("session_end", "Session ended.");
            sender.sendHtml(chatId, endMsg);
            sessionEndSent.put(chatId, true);
            sessionStartSent.put(chatId, false);
            log.info("Farewell sent to user {}", chatId);
        }

        if (currentTime.getHour() == 0 && currentTime.getMinute() == 0) {
            sessionStartSent.put(chatId, false);
            sessionEndSent.put(chatId, false);
        }
    }

    public void setNotificationsEnabled(long chatId, boolean enabled) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null) {
                settings = new UserSettings(chatId);
            }
            settings.setNotificationsEnabled(enabled);
            userSettingsDao.saveOrUpdate(settings);
            log.info("Notifications for user {}: {}", chatId, enabled ? "ON" : "OFF");
        } catch (SQLException e) {
            log.error("Error updating notifications for user {}: {}", chatId, e.getMessage(), e);
        }
    }

    public boolean isNotificationsEnabled(long chatId) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            return settings == null || settings.isNotificationsEnabled();
        } catch (SQLException e) {
            log.error("Error checking notifications for user {}: {}", chatId, e.getMessage(), e);
            return true;
        }
    }

    public void setUserEnabled(long chatId, boolean enabled) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null) {
                settings = new UserSettings(chatId);
            }
            settings.setUserEnabled(enabled);
            userSettingsDao.saveOrUpdate(settings);
            log.info("User {} status: {}", chatId, enabled ? "enabled" : "disabled");
        } catch (SQLException e) {
            log.error("Error updating user status for {}: {}", chatId, e.getMessage(), e);
        }
    }

    public boolean isUserEnabled(long chatId) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            return settings == null || settings.isUserEnabled();
        } catch (SQLException e) {
            log.error("Error checking user status for {}: {}", chatId, e.getMessage(), e);
            return true;
        }
    }

    public Map<Long, Boolean> getAllUsersStatus() {
        Map<Long, Boolean> result = new HashMap<>();
        try {
            List<UserSettings> all = userSettingsDao.findAll();
            for (UserSettings settings : all) {
                result.put(settings.getChatId(), settings.isUserEnabled());
            }
        } catch (SQLException e) {
            log.error("Error loading all users status: {}", e.getMessage(), e);
        }
        return result;
    }

    public List<String> getTradingPairs(long chatId) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null || settings.getTradingPairs() == null || settings.getTradingPairs().isEmpty()) {
                return List.of("EUR/USD", "GOLD");
            }
            return Arrays.asList(settings.getTradingPairs().split(","));
        } catch (SQLException e) {
            log.error("Error loading pairs for user {}: {}", chatId, e.getMessage(), e);
            return List.of("EUR/USD", "GOLD");
        }
    }

    public void setTradingPairs(long chatId, List<String> pairs) {
        try {
            UserSettings settings = userSettingsDao.findByChatId(chatId);
            if (settings == null) {
                settings = new UserSettings(chatId);
            }
            settings.setTradingPairs(String.join(",", pairs));
            userSettingsDao.saveOrUpdate(settings);
            log.info("User {} pairs updated: {}", chatId, pairs);
        } catch (SQLException e) {
            log.error("Error saving pairs for user {}: {}", chatId, e.getMessage(), e);
        }
    }

    public String buildNewsReport(DatePeriod period, List<String> userPairs, Importance minImportance) throws IOException {
        List<NewsItem> allNews = parser.getNews();
        List<NewsItem> filtered = allNews.stream()
                .filter(item -> period.contains(item.getEventTime()))
                .filter(item -> matchesPairs(item.getCurrency(), userPairs))
                .filter(item -> item.getImportanceEnum().ordinal() >= minImportance.ordinal())
                .sorted((a, b) -> a.getEventTime().compareTo(b.getEventTime()))
                .collect(Collectors.toList());

        log.debug("Filters: total={}, by period={}, by pairs={}",
                allNews.size(),
                allNews.stream().filter(i -> period.contains(i.getEventTime())).count(),
                filtered.size());

        return formatReport(period, filtered);
    }

    public boolean matchesPairs(String newsCurrency, List<String> userPairs) {
        if (userPairs == null || userPairs.isEmpty()) return true;

        String effectiveCurrency = newsCurrency;
        if ("XAU".equalsIgnoreCase(newsCurrency)) {
            effectiveCurrency = "GOLD";
        }

        for (String pair : userPairs) {
            for (String part : pair.split("/")) { 
                if (part.trim().equalsIgnoreCase(effectiveCurrency)) return true;
            }
        }
        return false;
    }

    public void sendNewsToUser(long chatId, DatePeriod period, List<String> userPairs, Importance minImportance) {
        if (!isUserEnabled(chatId)) {
            sender.sendHtml(chatId, "Your account is disabled. Contact administrator.");
            return;
        }

        try {
            String report = buildNewsReport(period, userPairs, minImportance);
            sender.sendLongHtml(chatId, report, TELEGRAM_MAX_LENGTH);
            log.info("News sent for '{}' to user chatId={}", period.getName(), chatId);
        } catch (IOException e) {
            log.error("Failed to fetch news: {}", e.getMessage());
            sender.sendHtml(chatId, lang.getMessages().getOrDefault("error_news_fetch", "Error fetching news"));
        }
    }
    
    private String escapeHtml(String text) {
        if (text == null) return null;
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;");
    }

    private String formatReport(DatePeriod period, List<NewsItem> items) {
        Map<String, String> msgs = lang.getMessages();
        Map<String, String> emojis = lang.getEmojis();

        String title = msgs.getOrDefault("news_report_title", "News for {period}")
                .replace("{period}", period.getName());

        if (items.isEmpty()) {
            return "<b>" + title + "</b>\n\n" + msgs.getOrDefault("no_news", "No news.");
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<b>").append(title).append("</b>\n\n");
        
        LocalDateTime now = TimeUtil.nowMoscow();
        String emojiCurrency = emojis.getOrDefault("currency", "C");
        String labelForecast = msgs.getOrDefault("label_forecast", "Forecast:");
        String labelActual = msgs.getOrDefault("label_actual", "Actual:");
        String labelPrevious = msgs.getOrDefault("label_previous", "Prev:");

        for (NewsItem item : items) {
            String impactEmoji = getImpactEmoji(item.getImportanceEnum(), emojis);
            String timeStr = TimeUtil.formatTime(item.getEventTime());
            String countdown = Countdown.from(item.getEventTime()).format(msgs);
            String category = categorizeNews(item.getTitle(), lang.getNewsCategories());

            sb.append(impactEmoji).append(" <b>").append(timeStr).append("</b>");
            if (item.getEventTime().isAfter(now)) {
                sb.append(" <i>(").append(countdown).append(")</i>");
            }
            if (category != null) {
                sb.append("\n ").append(category);
            }

            String countryName = lang.getCountries().getOrDefault(item.getCurrency(), item.getCurrency());
            sb.append("\n ").append(emojiCurrency).append(" ")
                    .append(countryName).append(" - ").append(escapeHtml(item.getTitle()));

            if (item.getForecast() != null) {
                sb.append("\n ").append(labelForecast).append(" ").append(escapeHtml(item.getForecast()));
            }

            if (item.getActual() != null) {
                Double actVal = TimeUtil.parseEconomicValue(item.getActual());
                Double foreVal = TimeUtil.parseEconomicValue(item.getForecast());
                String actualDisplay = escapeHtml(item.getActual());

                if (actVal != null && foreVal != null && foreVal != 0) {
                    double diff = actVal - foreVal;
                    boolean isPercent = (item.getActual().contains("%") || item.getForecast().contains("%"));
                    String sign = diff > 0 ? "+" : "";
                    String devText;

                    if (isPercent) {
                        devText = String.format("%s%.2f%%", sign, diff);
                    } else {
                        double pct = (diff / Math.abs(foreVal)) * 100;
                        devText = String.format("%s%.1f%%", sign, pct);
                    }

                    String emoji = diff > 0 ? "🟢" : (diff < 0 ? "🔴" : "⚪");
                    actualDisplay = String.format("%s %s (%s)", escapeHtml(item.getActual()), emoji, devText);
                }

                sb.append("\n ").append(labelActual).append(" ").append(actualDisplay);
            }

            if (item.getPrevious() != null) {
                sb.append("\n ").append(labelPrevious).append(" ").append(escapeHtml(item.getPrevious()));
            }

            String explanation = getExplanation(item.getTitle(), item.getImportanceEnum(), lang.getNewsExplanations());
            if (explanation != null) {
                for (String line : explanation.split("\n")) {
                    sb.append("\n ").append(line);
                }
            }

            sb.append("\n\n");
        }

        return sb.toString();
    }

    private String categorizeNews(String title, Map<String, String> categories) {
        if (title == null || categories == null) return null;
        String upperTitle = title.toUpperCase();
        String bestMatch = null;
        int bestLength = 0;

        for (Map.Entry<String, String> entry : categories.entrySet()) {
            String keyword = entry.getKey().toUpperCase();
            if (upperTitle.contains(keyword) && keyword.length() > bestLength) {
                bestMatch = entry.getValue();
                bestLength = keyword.length();
            }
        }
        return bestMatch;
    }

    private String getExplanation(String title, Importance importance, Map<String, String> explanations) {
        if (explanations == null || title == null) return null;
        if (importance == Importance.LOW) return null;

        String upperTitle = title.toUpperCase();

        String key = null;
        if (upperTitle.contains("FOMC")) key = "FOMC";
        else if (upperTitle.contains("INTEREST RATE") || upperTitle.contains("MONETARY POLICY") || upperTitle.contains("RATE"))
            key = "Interest Rate";
        else if (upperTitle.contains("NON-FARM") || upperTitle.contains("NFP")) key = "NFP";
        else if (upperTitle.contains("CPI")) key = "CPI";
        else if (upperTitle.contains("PPI")) key = "PPI";
        else if (upperTitle.contains("GDP")) key = "GDP";
        else if (upperTitle.contains("UNEMPLOYMENT") || upperTitle.contains("JOBLESS"))
            key = "Unemployment";
        else if (upperTitle.contains("RETAIL")) key = "Retail Sales";
        else if (upperTitle.contains("PMI") || upperTitle.contains("ISM")) key = "PMI";
        else if (upperTitle.contains("SPEAKS") || upperTitle.contains("SPEECH")) key = "Speech";
        else if (upperTitle.contains("PRESS CONFERENCE")) key = "Press Conference";
        else if (upperTitle.contains("MINUTES")) key = "Meeting Minutes";
        else if (upperTitle.contains("NATURAL GAS") || upperTitle.contains("GAS STORAGE"))
            key = "Natural Gas";

        if (key != null) {
            String explanation = explanations.get(key);
            if (explanation == null) {
                log.debug("Missing explanation key '{}' for news: {}", key, title);
            }
            return explanation;
        }
        return null;
    }

    private String getImpactEmoji(Importance importance, Map<String, String> emojis) {
        return switch (importance) {
            case HIGH -> emojis.getOrDefault("importance_high", "R");
            case MEDIUM -> emojis.getOrDefault("importance_medium", "Y");
            case LOW -> emojis.getOrDefault("importance_low", "G");
        };
    }

    public record TradingSession(LocalTime startTime, LocalTime endTime) {
    }
}