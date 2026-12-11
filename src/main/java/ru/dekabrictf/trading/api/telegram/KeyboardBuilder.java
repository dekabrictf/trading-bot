package ru.dekabrictf.trading.api.telegram;

import java.util.ArrayList;
import java.util.List;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

/**
 * Универсальный билдер для Inline-клавиатур Telegram.
 * Позволяет собирать кнопки построчно и генерировать готовый объект для отправки.
 */
public class KeyboardBuilder {

    private final List<List<InlineKeyboardButton>> rows = new ArrayList<>();
    private List<InlineKeyboardButton> currentRow = new ArrayList<>();

    /**
     * Добавить кнопку в текущий ряд.
     * @param text Текст на кнопке (можно брать из lang.json)
     * @param callbackData Скрытый ID, который получит бот при нажатии
     */
    public KeyboardBuilder button(String text, String callbackData) {
        InlineKeyboardButton btn = new InlineKeyboardButton();
        btn.setText(text);
        btn.setCallbackData(callbackData);
        currentRow.add(btn);
        return this;
    }

    /**
     * Завершить текущий ряд и перейти к следующему.
     */
    public KeyboardBuilder newRow() {
        if (!currentRow.isEmpty()) {
            rows.add(new ArrayList<>(currentRow));
            currentRow.clear();
        }
        return this;
    }

    public KeyboardBuilder row(String... texts) {
        for (String text : texts) {
            button(text, "cb_" + text.hashCode()); // Временная генерация ID, позже заменю на ручную
        }
        return newRow();
    }

    public InlineKeyboardMarkup build() {
        newRow(); 
        
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(rows);
        return markup;
    }

    public static InlineKeyboardMarkup backButton(String text, String callbackData) {
        return new KeyboardBuilder()
                .button(text, callbackData)
                .newRow()
                .build();
    }

    public static InlineKeyboardMarkup fromArray(String[] texts, String[] callbacks) {
        if (texts.length != callbacks.length) {
            throw new IllegalArgumentException("Длина массивов текста и callback должна совпадать");
        }
        KeyboardBuilder builder = new KeyboardBuilder();
        for (int i = 0; i < texts.length; i++) {
            builder.button(texts[i], callbacks[i]).newRow();
        }
        return builder.build();
    }
}