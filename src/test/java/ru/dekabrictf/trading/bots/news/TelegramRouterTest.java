package ru.dekabrictf.trading.bots.news;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.telegram.TelegramRouter;

public class TelegramRouterTest {

    private TelegramRouter router;
    private List<String> sentMessages; // Сюда будем сохранять всё, что "отправляет" бот

    @BeforeEach
    public void setUp() {
        sentMessages = new ArrayList<>();

        // 1. Создаем фейковый MessageSender (заглушку)
        MessageSender mockSender = new MessageSender() {
 
            public void send(long chatId, String text) { sentMessages.add(text); }
            public void sendHtml(long chatId, String text) { sentMessages.add(text); }
            public void sendWithKeyboard(long chatId, String text, InlineKeyboardMarkup kb) { 
                sentMessages.add(text + " [С КЛАВИАТУРОЙ]"); 
            }
        };

        // 2. Создаем конфиг языков вручную (без чтения файла, для скорости теста)
        LangConfig lang = new LangConfig();
        lang.setLocale("ru");
        
        Map<String, String> messages = new HashMap<>();
        messages.put("welcome", "👋 Привет! Я новостной бот.");
        messages.put("menu_title", "📋 Главное меню:");
        lang.setMessages(messages);

        Map<String, String> buttons = new HashMap<>();
        buttons.put("news", "📰 Новости");
        buttons.put("settings", "⚙️ Настройки");
        buttons.put("help", "ℹ️ Помощь");  // ← ДОБАВИТЬ
        lang.setButtons(buttons);
        // 3. Собираем роутер
        NewsBotHandlers handlers = new NewsBotHandlers(mockSender, lang, null);
        router = new TelegramRouter(handlers, mockSender);
        
        // 4. Добавляем тестового пользователя в whitelist
        router.setAllowedUsers(Arrays.asList(123456789L));
    }

    @Test
    public void testStartCommand() {
        // Имитируем сообщение "/start" от пользователя 123456789
        Update update = createFakeMessage(123456789L, "/start");

        // Отдаем роутеру
        router.handle(update);

        // Проверяем, что бот "отправил" приветствие
        assertEquals(1, sentMessages.size());
        assertEquals("👋 Привет! Я новостной бот.", sentMessages.get(0));
        System.out.println("✅ Тест /start пройден: " + sentMessages.get(0));
    }

    @Test
    public void testMenuCommand() {
        Update update = createFakeMessage(123456789L, "/menu");
        router.handle(update);

        assertEquals(1, sentMessages.size());
        // Проверяем, что текст меню и флаг клавиатуры на месте
        assertTrue(sentMessages.get(0).contains("📋 Главное меню:"));
        assertTrue(sentMessages.get(0).contains("[С КЛАВИАТУРОЙ]"));
        System.out.println("✅ Тест /menu пройден: " + sentMessages.get(0));
    }

    @Test
    public void testAccessDenied() {
        // Пользователь 999 НЕ в whitelist
        Update update = createFakeMessage(999L, "/menu");
        router.handle(update);

        assertEquals(1, sentMessages.size());
        assertEquals("⛔️ У вас нет доступа к этой команде.", sentMessages.get(0));
        System.out.println("✅ Тест доступа пройден: " + sentMessages.get(0));
    }

    // --- Утилиты для создания фейковых объектов Telegram ---
    private Update createFakeMessage(long userId, String text) {
        Update update = new Update();
        Message message = new Message();
        User user = new User();
        user.setId(userId);
        
        org.telegram.telegrambots.meta.api.objects.Chat chat = 
                new org.telegram.telegrambots.meta.api.objects.Chat();
        chat.setId(userId);
        
        message.setFrom(user);
        message.setChat(chat);  // <-- Было setChatId(userId), стало setChat(chat)
        message.setText(text);
        
        update.setMessage(message);
        return update;
    }
}