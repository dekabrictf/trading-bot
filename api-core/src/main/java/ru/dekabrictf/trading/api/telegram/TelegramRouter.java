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
import ru.dekabrictf.trading.api.annotation.Telegram.AdminOnly;
import ru.dekabrictf.trading.api.config.LangConfig;

@Slf4j
public class TelegramRouter {

    private final Object handlerBean;
    @Getter
    private final MessageSender sender;
    private final Set<Long> allowedUsers = new HashSet<>();
    private boolean restrictAccess = true;
    private Long adminChatId;
    private LangConfig langConfig;

    private final Map<String, Method> commandHandlers = new HashMap<>();
    private final Map<String, Method> callbackHandlers = new HashMap<>();
    private final List<MessageHandler> messageHandlers = new ArrayList<>();

    public TelegramRouter(Object handlerBean, MessageSender sender) {
        this.handlerBean = handlerBean;
        this.sender = sender;
        scanHandlers();
    }

    public void setAllowedUsers(Collection<Long> users) {
        this.allowedUsers.clear();
        this.allowedUsers.addAll(users);
        log.info("Allowed users: {}", users);
    }

    public void setRestrictAccess(boolean restrictAccess) {
        this.restrictAccess = restrictAccess;
        log.info("Access mode: {}", restrictAccess ? "PRIVATE" : "PUBLIC");
    }

    public void setAdminChatId(Long adminChatId) {
        this.adminChatId = adminChatId;
    }

    public void setLangConfig(LangConfig langConfig) {
        this.langConfig = langConfig;
    }

    public void handle(Update update) {
        try {
            if (update.hasMessage() && update.getMessage().hasText()) {
                handleMessage(update);
            } else if (update.hasCallbackQuery()) {
                handleCallback(update);
            }
        } catch (Exception e) {
            log.error("Error in TelegramRouter: {}", e.getMessage(), e);
        }
    }

    private void handleMessage(Update update) throws Exception {
        Message msg = update.getMessage();
        String text = msg.getText();
        long chatId = msg.getChatId();
        long userId = msg.getFrom().getId();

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

        for (MessageHandler handler : messageHandlers) {
            if (handler.pattern().matcher(text).matches()) {
                if (checkPermission(handler.method(), userId, chatId)) {
                    invoke(handler.method(), msg);
                }
                return;
            }
        }

        log.debug("Unknown message: {}", text);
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
            log.warn("Unknown callback_data: {}", callbackData);
            sender.send(chatId, resolveMessage("error.unknown_callback", "Unknown action."));
        }
    }

    private boolean checkPermission(Method method, long userId, long chatId) {
        if (method.isAnnotationPresent(AdminOnly.class)) {
            if (adminChatId == null || chatId != adminChatId) {
                sender.send(chatId, resolveMessage("error.admin_only", "Admin only."));
                log.warn("Admin-only access denied for user_id: {}", userId);
                return false;
            }
        }

        Telegram.Permission perm = method.getAnnotation(Telegram.Permission.class);
        if (perm == null || "all".equalsIgnoreCase(perm.value())) {
            return true;
        }

        if (!restrictAccess) {
            return true;
        }

        if (!allowedUsers.contains(userId)) {
            sender.send(chatId, resolveMessage("error.access_denied", "Access denied."));
            log.warn("Access denied for user_id: {}", userId);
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
                log.info("Registered command: {}", cmd);
            }
            if (method.isAnnotationPresent(Telegram.Callback.class)) {
                String cb = method.getAnnotation(Telegram.Callback.class).value();
                callbackHandlers.put(cb, method);
                log.info("Registered callback: {}", cb);
            }
            if (method.isAnnotationPresent(Telegram.Message.class)) {
                String regex = method.getAnnotation(Telegram.Message.class).regex();
                Pattern pattern = regex.isEmpty() ? Pattern.compile(".*") : Pattern.compile(regex);
                messageHandlers.add(new MessageHandler(method, pattern));
                log.info("Registered message pattern: {}", regex.isEmpty() ? "*" : regex);
            }
        }
    }

    private String resolveMessage(String key, String fallback) {
        if (langConfig != null && langConfig.getMessages() != null) {
            String msg = langConfig.getMessages().get(key);
            if (msg != null) return msg;
        }
        return fallback;
    }

    private record MessageHandler(Method method, Pattern pattern) {}
}