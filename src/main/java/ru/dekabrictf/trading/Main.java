package ru.dekabrictf.trading;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.annotation.Schedule;
import ru.dekabrictf.trading.api.aspect.ScheduledTaskService;
import ru.dekabrictf.trading.api.config.AppConfig;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.DatabaseConfig;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.DatabaseManager;
import ru.dekabrictf.trading.api.database.NewsItem;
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
import ru.dekabrictf.trading.bots.news.UserSettings;
import ru.dekabrictf.trading.bots.news.UserSettingsDao;

@Slf4j
public class Main {

    private NewsBot newsBot;
    private DatabaseManager dbManager;
    private HttpClientManager httpClient;
    private CachedForexFactoryParser cachedParser;
    private NewsService newsService;
    private ScheduledTaskService scheduler;
    private boolean running;

    public static void main(String[] args) {
        Main app = new Main();
        Runtime.getRuntime().addShutdownHook(new Thread(app::disable));
        app.enable();
    }

    public void enable() {
        try {
            log.info("=== APPLICATION START ===");

            ConfigLoader loader = ConfigLoader.getInstance();
            DatabaseConfig dbConfig = loader.loadDatabase();
            AppConfig appConfig = loader.loadApp();
            LangConfig langConfig = loader.loadLang();

            log.info("Starting {} v{} (environment: {})",
                appConfig.getApp().getName(),
                appConfig.getApp().getVersion(),
                appConfig.getApp().getEnvironment());

            applyTelegramProxy(appConfig.getProxy());

            dbManager = new DatabaseManager(
                dbConfig.getJdbcUrl(),
                dbConfig.getUsername(),
                dbConfig.getPassword()
            );

            dbManager.createTablesIfNotExist(NewsItem.class);
            dbManager.createTablesIfNotExist(UserSettings.class);

            UserSettingsDao userSettingsDao = dbManager.getUserSettingsDao();

            initHttpClient(appConfig);

            ForexFactoryParser realParser = new ForexFactoryParser(httpClient);
            cachedParser = new CachedForexFactoryParser(realParser, 10);

            initNewsBot(appConfig, langConfig, userSettingsDao);

            initScheduler(appConfig, langConfig, userSettingsDao);

            running = true;
            log.info("=== APPLICATION STARTED ===");
        } catch (Exception e) {
            log.error("CRITICAL ERROR: {}", e.getMessage(), e);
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

    private void initNewsBot(AppConfig appConfig, LangConfig langConfig, UserSettingsDao userSettingsDao) throws Exception {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        if (botConfig == null || !botConfig.isEnabled()) {
            log.warn("News bot is disabled in config.json");
            return;
        }

        String token = botConfig.getToken();
        String username = "TradingNewsBot";

        newsBot = new NewsBot(token, username);
        MessageSender sender = new TelegramMessageSender(newsBot);

        newsService = new NewsService(cachedParser, sender, langConfig, userSettingsDao);

        NewsBotHandlers handlers = new NewsBotHandlers(sender, langConfig, newsService);
        TelegramRouter router = new TelegramRouter(handlers, sender);

        router.setRestrictAccess(botConfig.isRestrictAccess());
        if (botConfig.getAllowedUsers() != null) {
            router.setAllowedUsers(Arrays.stream(botConfig.getAllowedUsers())
                .boxed()
                .toList());
        }

        newsBot.setRouter(router);

        TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
        botsApi.registerBot(newsBot);
        log.info("NewsBot registered and started");
    }

    private void initScheduler(AppConfig appConfig, LangConfig langConfig, UserSettingsDao userSettingsDao) throws Exception {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        if (botConfig == null || !botConfig.isEnabled()) return;

        scheduler = new ScheduledTaskService();
        MessageSender sender = new TelegramMessageSender(newsBot);

        Set<String> highPairs = new HashSet<>(
            botConfig.getPairs() != null ? botConfig.getPairs() : List.of("EUR/USD", "GOLD")
        );

        NewsScheduler newsScheduler = new NewsScheduler(
            cachedParser, sender, langConfig, newsService, userSettingsDao, highPairs
        );

        Schedule.Task newsTask = newsScheduler.getClass()
            .getMethod("checkHighImportanceNews")
            .getAnnotation(Schedule.Task.class);
        scheduler.register(newsScheduler, "checkHighImportanceNews", newsTask);
        log.info("Task 'checkHighImportanceNews' registered: period 900000ms");

        Schedule.Task sessionTask = newsScheduler.getClass()
            .getMethod("checkTradingSessions")
            .getAnnotation(Schedule.Task.class);
        scheduler.register(newsScheduler, "checkTradingSessions", sessionTask);
        log.info("Task 'checkTradingSessions' registered: period 60000ms");

        log.info("NewsScheduler registered (pairs: {})", highPairs);
    }

    private void applyTelegramProxy(AppConfig.ProxyConfig proxy) {
        if (proxy == null || !proxy.isEnabled()) {
            log.info("Telegram proxy not used (direct connection)");
            return;
        }

        ProxyType type = ProxyType.fromString(proxy.getType());
        if (type == ProxyType.SOCKS5) {
            System.setProperty("socksProxyHost", proxy.getHost());
            System.setProperty("socksProxyPort", String.valueOf(proxy.getPort()));
            log.info("SOCKS5 proxy for Telegram: {}:{}", proxy.getHost(), proxy.getPort());
        } else {
            System.setProperty("https.proxyHost", proxy.getHost());
            System.setProperty("https.proxyPort", String.valueOf(proxy.getPort()));
            log.info("HTTP proxy for Telegram: {}:{}", proxy.getHost(), proxy.getPort());
        }
    }

    public void disable() {
        if (!running) return;
        running = false;
        log.info("=== APPLICATION STOP ===");

        if (scheduler != null) scheduler.shutdown();
        if (httpClient != null) httpClient.shutdown();
        if (dbManager != null) dbManager.close();

        log.info("=== APPLICATION STOPPED ===");
    }
}