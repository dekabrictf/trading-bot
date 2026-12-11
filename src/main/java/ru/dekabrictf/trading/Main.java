package ru.dekabrictf.trading;

import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import ru.dekabrictf.trading.api.annotation.Schedule;
import ru.dekabrictf.trading.api.aspect.ScheduledTaskService;
import ru.dekabrictf.trading.api.config.AppConfig;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.DatabaseConfig;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.DatabaseManager;
import ru.dekabrictf.trading.api.enums.ProxyType;
import ru.dekabrictf.trading.api.http.HttpClientManager;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.parser.ForexFactoryParser;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.telegram.TelegramMessageSender;
import ru.dekabrictf.trading.api.telegram.TelegramRouter;
import ru.dekabrictf.trading.bots.news.NewsBot;
import ru.dekabrictf.trading.bots.news.NewsBotHandlers;
import ru.dekabrictf.trading.bots.news.NewsScheduler;
import ru.dekabrictf.trading.bots.news.NewsService;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class Main {

    private NewsBot newsBot;
    private DatabaseManager dbManager;
    private HttpClientManager httpClient;
    private CachedForexFactoryParser cachedParser;  // ОДИН кэш на всё приложение
    private NewsService newsService;                // ОДИН сервис на всё приложение
    private ScheduledTaskService scheduler;
    private boolean running;

    public static void main(String[] args) {
        Main app = new Main();
        Runtime.getRuntime().addShutdownHook(new Thread(app::disable));
        app.enable();
    }

    public void enable() {
        try {
            log.info("=== ЗАПУСК ПРИЛОЖЕНИЯ === 🚀");

            // 1. Загружаем конфиги
            ConfigLoader loader = ConfigLoader.getInstance();
            DatabaseConfig dbConfig = loader.loadDatabase();
            AppConfig appConfig = loader.loadApp();
            LangConfig langConfig = loader.loadLang();
            
            log.info("🚀 Запуск {} v{} (environment: {})",
            	    appConfig.getApp().getName(),
            	    appConfig.getApp().getVersion(),
            	    appConfig.getApp().getEnvironment());

            // 2. Прокси для Telegram (системные свойства JVM)
            applyTelegramProxy(appConfig.getProxy());

            // 3. Инициализируем БД
            dbManager = new DatabaseManager(
                    dbConfig.getJdbcUrl(),
                    dbConfig.getUsername(),
                    dbConfig.getPassword()
            );

            // 4. Инициализируем HTTP
            initHttpClient(appConfig);

            // 5. Создаём ОДИН кэшированный парсер (кэш 10 минут)
            ForexFactoryParser realParser = new ForexFactoryParser(httpClient);
            cachedParser = new CachedForexFactoryParser(realParser, 10);

            // 6. Инициализируем бота (создаёт newsService)
            initNewsBot(appConfig, langConfig);

            // 7. Инициализируем планировщик (использует тот же newsService)
            initScheduler(appConfig, langConfig);

            running = true;
            log.info("=== ПРИЛОЖЕНИЕ ЗАПУЩЕНО === ✅");

        } catch (Exception e) {
            log.error("❌ КРИТИЧЕСКАЯ ОШИБКА: {}", e.getMessage(), e);
            disable();
            System.exit(1);
        }
    }

    private void initHttpClient(AppConfig appConfig) {
        AppConfig.ProxyConfig proxyCfg = appConfig.getProxy();
        HttpClientManager.Builder httpBuilder = HttpClientManager.builder()
                .maxRetries(3)
                .userAgent("TradingCore/1.0");

        if (proxyCfg != null && proxyCfg.isEnabled()) {
            httpBuilder.proxy(
                    proxyCfg.getHost(),
                    proxyCfg.getPort(),
                    ProxyType.fromString(proxyCfg.getType())
            );
        }

        httpClient = httpBuilder.build();
    }

    private void initNewsBot(AppConfig appConfig, LangConfig langConfig) throws Exception {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        if (botConfig == null || !botConfig.isEnabled()) {
            log.warn("⚠️ Новостной бот отключен в config.json");
            return;
        }

        String token = botConfig.getToken();
        String username = "TradingNewsBot";

        newsBot = new NewsBot(token, username);
        MessageSender sender = new TelegramMessageSender(newsBot);

        // ОДИН экземпляр NewsService на всё приложение
        newsService = new NewsService(cachedParser, sender, langConfig);

        NewsBotHandlers handlers = new NewsBotHandlers(sender, langConfig, newsService);
        TelegramRouter router = new TelegramRouter(handlers, sender);

        // ← НОВОЕ: режим доступа из конфига
        router.setRestrictAccess(botConfig.isRestrictAccess());

        if (botConfig.getAllowedUsers() != null) {
            router.setAllowedUsers(Arrays.stream(botConfig.getAllowedUsers())
                    .boxed()
                    .toList());
        }

        newsBot.setRouter(router);

        TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
        botsApi.registerBot(newsBot);

        log.info("🤖 NewsBot зарегистрирован и запущен");
    }

    private void initScheduler(AppConfig appConfig, LangConfig langConfig) throws Exception {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        if (botConfig == null || !botConfig.isEnabled()) return;

        scheduler = new ScheduledTaskService();

        MessageSender sender = new TelegramMessageSender(newsBot);

        // Собираем список юзеров
        Set<Long> users = new HashSet<>();
        if (botConfig.getAllowedUsers() != null) {
            for (long id : botConfig.getAllowedUsers()) {
                users.add(id);
            }
        }

        // Список пар для HIGH-алертов
        Set<String> highPairs = new HashSet<>(
                botConfig.getPairs() != null ? botConfig.getPairs() : List.of("EUR/USD", "GOLD")
        );

        // Используем тот же newsService и cachedParser
        NewsScheduler newsScheduler = new NewsScheduler(
                cachedParser, sender, langConfig, newsService, users, highPairs
        );

        // Регистрируем задачу проверки HIGH-новостей (каждые 15 минут)
        Schedule.Task newsTask = newsScheduler.getClass()
                .getMethod("checkHighImportanceNews")
                .getAnnotation(Schedule.Task.class);
        scheduler.register(newsScheduler, "checkHighImportanceNews", newsTask);
        log.info("📅 Задача 'checkHighImportanceNews' зарегистрирована: период 900000мс");

        // Регистрируем задачу проверки торговых сессий (каждую минуту)
        Schedule.Task sessionTask = newsScheduler.getClass()
                .getMethod("checkTradingSessions")
                .getAnnotation(Schedule.Task.class);
        scheduler.register(newsScheduler, "checkTradingSessions", sessionTask);
        log.info("📅 Задача 'checkTradingSessions' зарегистрирована: период 60000мс");

        log.info("🕐 NewsScheduler зарегистрирован (пары: {}, юзеров: {})", highPairs, users.size());
    }

    private void applyTelegramProxy(AppConfig.ProxyConfig proxy) {
        if (proxy == null || !proxy.isEnabled()) {
            log.info("🌐 Прокси для Telegram не используется (прямое соединение)");
            return;
        }

        ProxyType type = ProxyType.fromString(proxy.getType());

        if (type == ProxyType.SOCKS5) {
            System.setProperty("socksProxyHost", proxy.getHost());
            System.setProperty("socksProxyPort", String.valueOf(proxy.getPort()));
            log.info("🌐 SOCKS5 прокси для Telegram: {}:{}", proxy.getHost(), proxy.getPort());
        } else {
            System.setProperty("https.proxyHost", proxy.getHost());
            System.setProperty("https.proxyPort", String.valueOf(proxy.getPort()));
            log.info("🌐 HTTP прокси для Telegram: {}:{}", proxy.getHost(), proxy.getPort());
        }
    }

    public void disable() {
        if (!running) return;
        running = false;
        log.info("=== ОСТАНОВКА ПРИЛОЖЕНИЯ ===");
        if (scheduler != null) scheduler.shutdown();
        if (httpClient != null) httpClient.shutdown();
        if (dbManager != null) dbManager.close();
        log.info("=== ПРИЛОЖЕНИЕ ОСТАНОВЛЕНО === 👋");
    }
}