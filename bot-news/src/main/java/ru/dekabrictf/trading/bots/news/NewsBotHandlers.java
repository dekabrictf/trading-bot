package ru.dekabrictf.trading.bots.news;

import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import ru.dekabrictf.trading.api.annotation.Telegram;
import ru.dekabrictf.trading.api.annotation.Telegram.AdminOnly;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.enums.Importance;
import ru.dekabrictf.trading.api.telegram.KeyboardBuilder;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.time.periods.Today;
import ru.dekabrictf.trading.api.time.periods.Tomorrow;
import ru.dekabrictf.trading.api.time.periods.Week;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
public class NewsBotHandlers {

    private enum SettingState { NONE, AWAITING_START_TIME, AWAITING_END_TIME, AWAITING_PAIRS }

    private final Map<Long, SettingState> userStates = new ConcurrentHashMap<>();
    private final Map<Long, String> tempSettings = new ConcurrentHashMap<>();

    private final MessageSender sender;
    @lombok.NonNull
    private final LangConfig lang;
    private final NewsService newsService;

    public NewsBotHandlers(MessageSender sender, LangConfig lang, NewsService newsService) {
        this.sender = sender;
        this.lang = lang;
        this.newsService = newsService;
    }

    @Telegram.Command("/reload")
    @AdminOnly
    public void onReload(Message msg) {
        ConfigLoader.getInstance().reloadLang();
        sender.send(msg.getChatId(), lang.getMessages().getOrDefault("success.lang_reloaded", "Lang reloaded."));
    }
    
    @Telegram.Command("/start")
    @Telegram.Permission("all")
    public void onStart(Message msg) {
        sender.sendHtml(msg.getChatId(), lang.getMessages().getOrDefault("welcome", "Hello!"));
    }

    @Telegram.Command("/menu")
    @Telegram.Permission("user")
    public void onMenu(Message msg) {
        sendMainMenu(msg.getChatId());
    }

    @Telegram.Callback("cmd_menu")
    @Telegram.Permission("user")
    public void onBackToMenu(CallbackQuery query) {
        sendMainMenu(query.getMessage().getChatId());
    }

    private void sendMainMenu(long chatId) {
        InlineKeyboardMarkup keyboard = new KeyboardBuilder()
                .button(lang.getButtons().get("news"), "cmd_news")
                .newRow()
                .button(lang.getButtons().get("settings"), "cmd_settings")
                .newRow()
                .button(lang.getButtons().get("help"), "cmd_help")
                .build();
        sender.sendWithKeyboard(chatId,
                lang.getMessages().getOrDefault("menu_title", "Menu:"), keyboard);
    }

    @Telegram.Callback("cmd_news")
    @Telegram.Permission("user")
    public void onNewsClick(CallbackQuery query) {
        InlineKeyboardMarkup keyboard = new KeyboardBuilder()
                .button(lang.getButtons().get("period_today"), "news_today")
                .button(lang.getButtons().get("period_tomorrow"), "news_tomorrow")
                .newRow()
                .button(lang.getButtons().get("period_week"), "news_week")
                .build();
        sender.sendWithKeyboard(query.getMessage().getChatId(),
                lang.getMessages().getOrDefault("news_title", "Select period:"), keyboard);
    }

    @Telegram.Callback("news_today")
    @Telegram.Permission("user")
    public void onNewsToday(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        newsService.sendNewsToUser(chatId, new Today(), newsService.getTradingPairs(chatId), Importance.LOW);
    }

    @Telegram.Callback("news_tomorrow")
    @Telegram.Permission("user")
    public void onNewsTomorrow(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        newsService.sendNewsToUser(chatId, new Tomorrow(), newsService.getTradingPairs(chatId), Importance.LOW);
    }

    @Telegram.Callback("news_week")
    @Telegram.Permission("user")
    public void onNewsWeek(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        newsService.sendNewsToUser(chatId, new Week(), newsService.getTradingPairs(chatId), Importance.LOW);
    }

    @Telegram.Callback("cmd_settings")
    @Telegram.Permission("user")
    public void onSettingsClick(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        userStates.put(chatId, SettingState.NONE);
        InlineKeyboardMarkup keyboard = new KeyboardBuilder()
                .button(lang.getButtons().get("btn_setup_hours"), "setup_hours")
                .newRow()
                .button(lang.getButtons().get("btn_setup_pairs"), "setup_pairs")
                .newRow()
                .button(lang.getButtons().get("btn_back"), "cmd_menu")
                .build();
        sender.sendWithKeyboard(chatId,
                lang.getMessages().getOrDefault("settings_main_title", "Settings"), keyboard);
    }

    @Telegram.Callback("setup_hours")
    @Telegram.Permission("user")
    public void onSetupHoursClick(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        userStates.put(chatId, SettingState.AWAITING_START_TIME);
        String warning = lang.getMessages().getOrDefault("warning_msk_time", "Time is in MSK.");
        String prompt = lang.getMessages().getOrDefault("prompt_start_time", "When does the session start?");
        sender.sendHtml(chatId, warning + "\n\n" + prompt);
    }

    @Telegram.Callback("setup_pairs")
    @Telegram.Permission("user")
    public void onSetupPairsClick(CallbackQuery query) {
        long chatId = query.getMessage().getChatId();
        List<String> currentPairs = newsService.getTradingPairs(chatId);
        String pairsText = String.join(", ", currentPairs);
        
        String message = lang.getMessages().getOrDefault("current_pairs", "Current pairs: ") + pairsText 
            + "\n\n" + lang.getMessages().getOrDefault("send_new_pairs", "Send new pairs separated by comma:");
        
        userStates.put(chatId, SettingState.AWAITING_PAIRS);
        sender.sendHtml(chatId, message);
    }

    @Telegram.Callback("cmd_help")
    @Telegram.Permission("user")
    public void onHelpClick(CallbackQuery query) {
        sender.sendHtml(query.getMessage().getChatId(),
                lang.getMessages().getOrDefault("help_text", "Help"));
    }

    @Telegram.Message(regex = ".*")
    @Telegram.Permission("user")
    public void onAnyText(Message msg) {
        long chatId = msg.getChatId();
        String text = msg.getText();

        if (text == null || text.startsWith("/")) return;

        SettingState state = userStates.getOrDefault(chatId, SettingState.NONE);
        if (state == SettingState.NONE) return;

        if (state == SettingState.AWAITING_PAIRS) {
            List<String> newPairs = Arrays.asList(text.split(","))
                    .stream()
                    .map(String::trim)
                    .filter(p -> !p.isEmpty())
                    .collect(Collectors.toList());
            
            newsService.setTradingPairs(chatId, newPairs);
            userStates.put(chatId, SettingState.NONE);
            
            String confirm = lang.getMessages().getOrDefault("pairs_updated", "Pairs updated: ") 
                + String.join(", ", newPairs);
            sender.sendHtml(chatId, confirm);
            return;
        }

        LocalTime time = parseTime(text.trim());
        if (time == null) {
            String error = lang.getMessages().getOrDefault("error_invalid_time", "Invalid format.");
            sender.sendHtml(chatId, error);
            return;
        }

        String timeStr = time.format(DateTimeFormatter.ofPattern("HH:mm"));

        if (state == SettingState.AWAITING_START_TIME) {
            tempSettings.put(chatId, timeStr);
            userStates.put(chatId, SettingState.AWAITING_END_TIME);
            String confirm = lang.getMessages().getOrDefault("confirm_start_time", "Start: {time}")
                    .replace("{time}", timeStr);
            sender.sendHtml(chatId, confirm);
        } else if (state == SettingState.AWAITING_END_TIME) {
            String startTime = tempSettings.getOrDefault(chatId, "00:00");
            String endTime = timeStr;
            
            LocalTime start = LocalTime.parse(startTime, DateTimeFormatter.ofPattern("HH:mm"));
            LocalTime end = LocalTime.parse(endTime, DateTimeFormatter.ofPattern("HH:mm"));
            newsService.setTradingSession(chatId, start, end);
            
            userStates.put(chatId, SettingState.NONE);
            tempSettings.remove(chatId);
            
            String confirm = lang.getMessages().getOrDefault("confirm_end_time", "End: {time}")
                    .replace("{time}", endTime);
            sender.sendHtml(chatId, confirm);
        }
    }

    private LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text, DateTimeFormatter.ofPattern("H:mm"));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}