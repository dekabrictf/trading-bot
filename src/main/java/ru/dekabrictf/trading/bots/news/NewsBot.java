package ru.dekabrictf.trading.bots.news;

import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ru.dekabrictf.trading.api.telegram.TelegramRouter;

@Slf4j
public class NewsBot extends TelegramLongPollingBot {

    private final String botUsername;
    private TelegramRouter router;

    public NewsBot(String botToken, String botUsername) {
        super(botToken);
        this.botUsername = botUsername;
        log.info("🤖 NewsBot создан (username: {})", botUsername);
    }

    public void setRouter(TelegramRouter router) {
        this.router = router;
    }

    public void onUpdateReceived(Update update) {
        if (router != null) {
            router.handle(update);
        } else {
            log.warn("⚠️ Router не установлен, обновление проигнорировано");
        }
    }

    public String getBotUsername() {
        return botUsername;
    }

    public void sendSilent(long chatId, String text) {
        try {
            var msg = new org.telegram.telegrambots.meta.api.methods.send.SendMessage();
            msg.setChatId(chatId);
            msg.setText(text);
            msg.setParseMode("HTML");
            execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки: {}", e.getMessage());
        }
    }
}