package ru.dekabrictf.trading.api.telegram;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.annotation.Telegram;

@Slf4j
public class TelegramRouter {

    private final Object handlerBean;
    @Getter
    private final MessageSender sender;
    private final Set<Long> allowedUsers = new HashSet<>();
    private boolean restrictAccess = true;  // ← НОВОЕ ПОЛЕ

    // Карты для быстрого поиска методов
    private final Map<String, Method> commandHandlers = new HashMap<>();
    private final Map<String, Method> callbackHandlers = new HashMap<>();
    private final List<MessageHandler> messageHandlers = new ArrayList<>();

    public TelegramRouter(Object handlerBean, MessageSender sender) {
        this.handlerBean = handlerBean;
        this.sender = sender;
        scanHandlers();
    }

    /**
     * Добавить ID пользователей, которым разрешено пользоваться ботом.
     */
    public void setAllowedUsers(Collection<Long> users) {
        this.allowedUsers.clear();
        this.allowedUsers.addAll(users);
        log.info("🔐 Разрешенные пользователи: {}", users);
    }

    /**
     * Установить режим доступа: true = только список, false = все.
     */
    public void setRestrictAccess(boolean restrictAccess) {
        this.restrictAccess = restrictAccess;
        log.info("🔐 Режим доступа: {}", restrictAccess ? "ПРИВАТНЫЙ (только список)" : "ПУБЛИЧНЫЙ (все)");
    }

    /**
     * Главная точка входа. Вызывается из onUpdateReceived(Update update) твоего бота.
     */
    public void handle(Update update) {
        try {
            if (update.hasMessage() && update.getMessage().hasText()) {
                handleMessage(update);
            } else if (update.hasCallbackQuery()) {
                handleCallback(update);
            }
        } catch (Exception e) {
            log.error("❌ Ошибка в TelegramRouter: {}", e.getMessage(), e);
        }
    }

    // --- Внутренняя логика ---

    private void handleMessage(Update update) throws Exception {
        Message msg = update.getMessage();
        String text = msg.getText();
        long chatId = msg.getChatId();
        long userId = msg.getFrom().getId();

        // 1. Проверяем команду (/start, /news)
        if (text.startsWith("/")) {
            String command = text.split(" ")[0].toLowerCase();
            Method method = commandHandlers.get(command);
            if (method != null) {
                if (checkPermission(method, userId, chatId)) {
                    invoke(method, msg);
                }
                return;
            }
        }

        // 2. Проверяем текстовые паттерны (@Telegram.Message)
        for (MessageHandler handler : messageHandlers) {
            if (handler.pattern().matcher(text).matches()) {
                if (checkPermission(handler.method(), userId, chatId)) {
                    invoke(handler.method(), msg);
                }
                return;
            }
        }

        log.debug("Неизвестное сообщение: {}", text);
    }

    private void handleCallback(Update update) throws Exception {
        CallbackQuery query = update.getCallbackQuery();
        String callbackData = query.getData();
        long userId = query.getFrom().getId();
        long chatId = query.getMessage().getChatId();

        Method method = callbackHandlers.get(callbackData);
        if (method != null) {
            if (checkPermission(method, userId, chatId)) {
                invoke(method, query);
            }
        } else {
            log.warn("⚠️ Неизвестный callback_data: {}", callbackData);
        }
    }

    private boolean checkPermission(Method method, long userId, long chatId) {
        Telegram.Permission perm = method.getAnnotation(Telegram.Permission.class);
        if (perm == null || "all".equalsIgnoreCase(perm.value())) {
            return true;
        }

        // Если публичный режим — пускаем всех
        if (!restrictAccess) {
            return true;
        }

        // Если приватный — проверяем список
        if (!allowedUsers.contains(userId)) {
            sender.send(chatId, "⛔️ У вас нет доступа к этой команде.");
            log.warn("🚫 Попытка доступа без прав от user_id: {}", userId);
            return false;
        }
        return true;
    }

    private void invoke(Method method, Object argument) throws Exception {
        method.setAccessible(true);
        method.invoke(handlerBean, argument);
    }

    private void scanHandlers() {
        for (Method method : handlerBean.getClass().getDeclaredMethods()) {
            if (method.isAnnotationPresent(Telegram.Command.class)) {
                String cmd = method.getAnnotation(Telegram.Command.class).value().toLowerCase();
                commandHandlers.put(cmd, method);
                log.info("🔗 Зарегистрирована команда: {}", cmd);
            }
            if (method.isAnnotationPresent(Telegram.Callback.class)) {
                String cb = method.getAnnotation(Telegram.Callback.class).value();
                callbackHandlers.put(cb, method);
                log.info("🔗 Зарегистрирован callback: {}", cb);
            }
            if (method.isAnnotationPresent(Telegram.Message.class)) {
                String regex = method.getAnnotation(Telegram.Message.class).regex();
                Pattern pattern = regex.isEmpty() ? Pattern.compile(".*") : Pattern.compile(regex);
                messageHandlers.add(new MessageHandler(method, pattern));
                log.info("🔗 Зарегистрирован текстовый паттерн: {}", regex.isEmpty() ? "*" : regex);
            }
        }
    }

    // Вспомогательный record для хранения метода и его регулярного выражения
    private record MessageHandler(Method method, Pattern pattern) {}
}