package ru.dekabrictf.trading.bots.news;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.NewsItem;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.time.Countdown;
import ru.dekabrictf.trading.api.time.DatePeriod;
import ru.dekabrictf.trading.api.time.TimeUtil;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
public class NewsService {

    private static final int TELEGRAM_MAX_LENGTH = 4000;

    private final CachedForexFactoryParser parser;
    private final MessageSender sender;
    private final LangConfig lang;

    // Хранение настроек торговой сессии
    private final Map<Long, TradingSession> userSessions = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> sessionStartSent = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> sessionEndSent = new ConcurrentHashMap<>();

    // Хранение статуса уведомлений и пользователей
    private final Set<Long> disabledUsers = ConcurrentHashMap.newKeySet();
    private final Map<Long, Boolean> userEnabledStatus = new ConcurrentHashMap<>();

    public NewsService(CachedForexFactoryParser parser, MessageSender sender, LangConfig lang) {
        this.parser = parser;
        this.sender = sender;
        this.lang = lang;
    }

    // ==================== НАСТРОЙКИ СЕССИИ ====================

    public void setTradingSession(long chatId, LocalTime startTime, LocalTime endTime) {
        userSessions.put(chatId, new TradingSession(startTime, endTime));
        sessionStartSent.remove(chatId);
        sessionEndSent.remove(chatId);
        log.info("💾 Пользователь {} настроил сессию: {} - {} МСК", chatId, startTime, endTime);
    }

    public TradingSession getTradingSession(long chatId) {
        return userSessions.get(chatId);
    }

    public boolean hasTradingSession(long chatId) {
        return userSessions.containsKey(chatId);
    }

    // ==================== ПРОВЕРКА СЕССИИ ====================

    public void checkTradingSession(long chatId) {
        if (!isNotificationsEnabled(chatId) || !isUserEnabled(chatId)) return;

        TradingSession session = userSessions.get(chatId);
        if (session == null) return;

        LocalDateTime now = LocalDateTime.now();
        DayOfWeek dayOfWeek = now.getDayOfWeek();
        LocalTime currentTime = now.toLocalTime();

        // Выходные
        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            if (!sessionStartSent.getOrDefault(chatId, false)) {
                String weekendMsg = lang.getMessages().getOrDefault("session_weekend", "📅 Сегодня выходной.");
                sender.sendHtml(chatId, weekendMsg);
                sessionStartSent.put(chatId, true);
                sessionEndSent.put(chatId, true);
            }
            return;
        }

        // Начало сессии
        boolean isStartTime = currentTime.getHour() == session.startTime().getHour()
                && currentTime.getMinute() == session.startTime().getMinute();
        if (isStartTime && !sessionStartSent.getOrDefault(chatId, false)) {
            String startMsg = lang.getMessages().getOrDefault("session_start", "🌅 Привет, трейдер!");
            sender.sendHtml(chatId, startMsg);
            sessionStartSent.put(chatId, true);
            sessionEndSent.put(chatId, false);
            log.info("🌅 Приветствие отправлено пользователю {}", chatId);
        }

        // Конец сессии
        boolean isEndTime = currentTime.getHour() == session.endTime().getHour()
                && currentTime.getMinute() == session.endTime().getMinute();
        if (isEndTime && !sessionEndSent.getOrDefault(chatId, false)) {
            String endMsg = lang.getMessages().getOrDefault("session_end", "🌆 Сессия завершена.");
            sender.sendHtml(chatId, endMsg);
            sessionEndSent.put(chatId, true);
            sessionStartSent.put(chatId, false);
            log.info("🌆 Прощание отправлено пользователю {}", chatId);
        }

        // Сброс в полночь
        if (currentTime.getHour() == 0 && currentTime.getMinute() == 0) {
            sessionStartSent.put(chatId, false);
            sessionEndSent.put(chatId, false);
        }
    }

    // ==================== УВЕДОМЛЕНИЯ И ПОЛЬЗОВАТЕЛИ ====================

    public void setNotificationsEnabled(long chatId, boolean enabled) {
        if (enabled) {
            disabledUsers.remove(chatId);
        } else {
            disabledUsers.add(chatId);
        }
        log.info("🔔 Уведомления для {}: {}", chatId, enabled ? "ВКЛ" : "ВЫКЛ");
    }

    public boolean isNotificationsEnabled(long chatId) {
        return !disabledUsers.contains(chatId);
    }

    public void setUserEnabled(long chatId, boolean enabled) {
        userEnabledStatus.put(chatId, enabled);
    }

    public boolean isUserEnabled(long chatId) {
        return userEnabledStatus.getOrDefault(chatId, true);
    }

    public Map<Long, Boolean> getAllUsersStatus() {
        return Collections.unmodifiableMap(userEnabledStatus);
    }

    // ==================== НОВОСТИ ====================

    public String buildNewsReport(DatePeriod period, List<String> userPairs, Importance minImportance) throws IOException {
        List<NewsItem> allNews = parser.getNews();

        List<NewsItem> filtered = allNews.stream()
                .filter(item -> period.contains(item.getEventTime()))
                .filter(item -> matchesPairs(item.getCurrency(), userPairs))
                .filter(item -> item.getImportanceEnum().ordinal() >= minImportance.ordinal())
                .sorted((a, b) -> a.getEventTime().compareTo(b.getEventTime()))
                .collect(Collectors.toList());

        log.debug("🔎 Фильтры: всего={}, по периоду={}, по парам={}",
                allNews.size(),
                allNews.stream().filter(i -> period.contains(i.getEventTime())).count(),
                filtered.size());

        return formatReport(period, filtered);
    }

    private boolean matchesPairs(String newsCurrency, List<String> userPairs) {
        if (userPairs == null || userPairs.isEmpty()) return true;
        
        // Маппинг для золота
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
            sender.sendHtml(chatId, "⛔️ Ваш аккаунт отключён. Обратитесь к администратору.");
            return;
        }
        
        try {
            String report = buildNewsReport(period, userPairs, minImportance);
            sender.sendLongHtml(chatId, report, TELEGRAM_MAX_LENGTH);
            log.info("✅ Отправлены новости за '{}' юзеру chatId={}", period.getName(), chatId);
        } catch (IOException e) {
            log.error("❌ Не удалось получить новости: {}", e.getMessage());
            sender.sendHtml(chatId, lang.getMessages().getOrDefault("error_news_fetch", "⚠️ Ошибка"));
        }
    }

    private String formatReport(DatePeriod period, List<NewsItem> items) {
        Map<String, String> msgs = lang.getMessages();
        Map<String, String> emojis = lang.getEmojis();

        String title = msgs.getOrDefault("news_report_title", "📰 Новостей за {period}")
                .replace("{period}", period.getName());

        if (items.isEmpty()) {
            return "<b>" + title + "</b>\n\n" + msgs.getOrDefault("no_news", "Новостей нет.");
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<b>").append(title).append("</b>\n\n");

        LocalDateTime now = LocalDateTime.now();
        String emojiCurrency = emojis.getOrDefault("currency", "💱");
        String labelForecast = msgs.getOrDefault("label_forecast", "📊 Прогноз:");
        String labelActual = msgs.getOrDefault("label_actual", "✅ Факт:");
        String labelPrevious = msgs.getOrDefault("label_previous", "⏪ Пред.:");
        
        log.info("🔧 DEBUG: explanations={}, categories={}, countries={}",
                lang.getNewsExplanations() == null ? "NULL" : lang.getNewsExplanations().size(),
                lang.getNewsCategories() == null ? "NULL" : lang.getNewsCategories().size(),
                lang.getCountries() == null ? "NULL" : lang.getCountries().size());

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
                sb.append("\n   ").append(category);
            }

            // Страна и валюта
            String countryName = lang.getCountries().getOrDefault(item.getCurrency(), item.getCurrency());
            sb.append("\n   ").append(emojiCurrency).append(" ")
              .append(countryName).append(" — ").append(item.getTitle());

            // --- НОВОЕ: Прогноз, Факт с отклонением, Предыдущее ---
            if (item.getForecast() != null) {
                sb.append("\n   ").append(labelForecast).append(" ").append(item.getForecast());
            }

            if (item.getActual() != null) {
                Double actVal = TimeUtil.parseEconomicValue(item.getActual());
                Double foreVal = TimeUtil.parseEconomicValue(item.getForecast());

                String actualDisplay = item.getActual();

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
                    actualDisplay = String.format("%s %s (%s)", item.getActual(), emoji, devText);
                }
                sb.append("\n   ").append(labelActual).append(" ").append(actualDisplay);
            }

            if (item.getPrevious() != null) {
                sb.append("\n   ").append(labelPrevious).append(" ").append(item.getPrevious());
            }

            // --- НОВОЕ: Подсказка для трейдера ---
            String explanation = getExplanation(item.getTitle(), item.getImportanceEnum(), lang.getNewsExplanations());
            if (explanation != null) {
                for (String line : explanation.split("\n")) {
                    sb.append("\n   ").append(line);
                }
            }

            sb.append("\n\n");
        }
        return sb.toString();
    }

    // ==================== УТИЛИТЫ ====================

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

        if (upperTitle.contains("FOMC")) return explanations.get("FOMC");
        if (upperTitle.contains("INTEREST RATE") || upperTitle.contains("MONETARY POLICY") || upperTitle.contains("RATE")) return explanations.get("Interest Rate");
        if (upperTitle.contains("NON-FARM") || upperTitle.contains("NFP")) return explanations.get("NFP");
        if (upperTitle.contains("CPI")) return explanations.get("CPI");
        if (upperTitle.contains("PPI")) return explanations.get("PPI");
        if (upperTitle.contains("GDP")) return explanations.get("GDP");
        if (upperTitle.contains("UNEMPLOYMENT") || upperTitle.contains("JOBLESS")) return explanations.get("Unemployment");
        if (upperTitle.contains("RETAIL")) return explanations.get("Retail Sales");
        if (upperTitle.contains("PMI") || upperTitle.contains("ISM")) return explanations.get("PMI");
        if (upperTitle.contains("SPEAKS") || upperTitle.contains("SPEECH")) return explanations.get("Speech");
        if (upperTitle.contains("PRESS CONFERENCE")) return explanations.get("Press Conference");
        if (upperTitle.contains("MINUTES")) return explanations.get("Meeting Minutes");
        if (upperTitle.contains("NATURAL GAS") || upperTitle.contains("GAS STORAGE")) return explanations.get("Natural Gas");

        return null;
    }

    private String getImpactEmoji(Importance importance, Map<String, String> emojis) {
        return switch (importance) {
            case HIGH -> emojis.getOrDefault("importance_high", "🔴");
            case MEDIUM -> emojis.getOrDefault("importance_medium", "🟡");
            case LOW -> emojis.getOrDefault("importance_low", "🟢");
        };
    }

    public record TradingSession(LocalTime startTime, LocalTime endTime) {}
}