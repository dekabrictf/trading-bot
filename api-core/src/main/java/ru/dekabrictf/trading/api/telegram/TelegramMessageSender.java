package ru.dekabrictf.trading.api.telegram;

import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ru.dekabrictf.trading.bots.news.NewsBot;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public class TelegramMessageSender implements MessageSender {

    private final NewsBot bot;

    public TelegramMessageSender(NewsBot bot) {
        this.bot = bot;
    }

    @Override
    public void send(long chatId, String text) {
        SendMessage msg = new SendMessage();
        msg.setChatId(chatId);
        msg.setText(text);
        try {
            bot.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки Telegram сообщения: {}", e.getMessage());
        }
    }

    @Override
    public void sendHtml(long chatId, String text) {
        SendMessage msg = new SendMessage();
        msg.setChatId(chatId);
        msg.setText(text);
        msg.setParseMode("HTML");
        try {
            bot.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки Telegram сообщения: {}", e.getMessage());
        }
    }

    @Override
    public void sendWithKeyboard(long chatId, String text, InlineKeyboardMarkup kb) {
        SendMessage msg = new SendMessage();
        msg.setChatId(chatId);
        msg.setText(text);
        msg.setParseMode("HTML");
        msg.setReplyMarkup(kb);
        try {
            bot.execute(msg);
        } catch (TelegramApiException e) {
            log.error("Ошибка отправки Telegram сообщения: {}", e.getMessage());
        }
    }

    /**
     * Отправляет длинное HTML-сообщение, разбивая на части по maxLength.
     * Telegram лимит: 4096 символов для HTML.
     */
    @Override
    public void sendLongHtml(long chatId, String text, int maxLength) {
        if (text == null || text.isEmpty()) return;

        if (text.length() <= maxLength) {
            sendHtml(chatId, text);
            return;
        }

        List<String> parts = splitMessage(text, maxLength);
        log.info("📨 Длинное сообщение разбито на {} частей (всего {} символов)", parts.size(), text.length());

        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i);
            String header = parts.size() > 1 ? String.format("<i>(%d/%d)</i>\n\n", i + 1, parts.size()) : "";
            sendHtml(chatId, header + part);

            if (i < parts.size() - 1) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    /**
     * Режет текст на части, не разрывая строки посередине.
     */
    private List<String> splitMessage(String text, int maxLength) {
        List<String> parts = new ArrayList<>();
        String[] lines = text.split("\n");
        StringBuilder current = new StringBuilder();

        for (String line : lines) {
            if (line.length() > maxLength) {
                if (current.length() > 0) {
                    parts.add(current.toString());
                    current = new StringBuilder();
                }
                int pos = 0;
                while (pos < line.length()) {
                    int end = Math.min(pos + maxLength, line.length());
                    parts.add(line.substring(pos, end));
                    pos = end;
                }
                continue;
            }

            int needed = current.length() == 0 ? line.length() : current.length() + 1 + line.length();
            if (needed > maxLength && current.length() > 0) {
                parts.add(current.toString());
                current = new StringBuilder();
            }

            if (current.length() > 0) current.append("\n");
            current.append(line);
        }

        if (current.length() > 0) {
            parts.add(current.toString());
        }

        return parts;
    }
}