package ru.dekabrictf.trading.api.telegram;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

public interface MessageSender {

    void send(long chatId, String text);

    void sendHtml(long chatId, String text);

    void sendWithKeyboard(long chatId, String text, InlineKeyboardMarkup kb);

    /**
     * Отправляет длинное сообщение, разбивая на части.
     * По умолчанию — обычная отправка. Переопределяется в TelegramMessageSender.
     */
    default void sendLongHtml(long chatId, String text, int maxLength) {
        sendHtml(chatId, text);
    }
}