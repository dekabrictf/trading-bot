package ru.dekabrictf.trading;

import lombok.extern.slf4j.Slf4j;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import ru.dekabrictf.trading.api.admin.CommandListener;
import ru.dekabrictf.trading.api.config.AppConfig;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.DatabaseConfig;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.DatabaseManager;
import ru.dekabrictf.trading.api.enums.ProxyType;
import ru.dekabrictf.trading.api.http.HttpClientManager;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.parser.ForexFactoryParser;
import ru.dekabrictf.trading.api.scheduler.SafeTask;
import ru.dekabrictf.trading.api.telegram.MessageSender;
import ru.dekabrictf.trading.api.telegram.TelegramMessageSender;
import ru.dekabrictf.trading.api.telegram.TelegramRouter;
import ru.dekabrictf.trading.bots.news.NewsBot;
import ru.dekabrictf.trading.bots.news.NewsBotHandlers;
import ru.dekabrictf.trading.bots.news.NewsScheduler;
import ru.dekabrictf.trading.bots.news.NewsService;
import ru.dekabrictf.trading.bots.news.dao.UserSettingsDao;
import ru.dekabrictf.trading.bots.news.entity.UserSettings;
import ru.dekabrictf.trading.model.NewsItem;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class Application {

    private DatabaseManager dbManager;
    private HttpClientManager httpClient;
    private CachedForexFactoryParser cachedParser;
    private NewsService newsService;
    private NewsBot newsBot;
    private ScheduledExecutorService scheduler;
    private boolean running;
    private CommandListener commandListener;

    public void start() {
        try {
            log.info("Application start initiated");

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
            log.info("Application started successfully");
        } catch (Exception e) {
            log.error("Critical error during application startup", e);
            stop();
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
            log.info("HTTP client configured with {} proxy", proxyCfg.getType());
        } else {
            log.info("HTTP client configured for direct connection");
        }
        httpClient = httpBuilder.build();
    }

    private void initNewsBot(AppConfig appConfig, LangConfig langConfig, UserSettingsDao userSettingsDao) throws Exception {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        if (botConfig == null || !botConfig.isEnabled()) {
            log.warn("News bot is disabled in config.json");
            return;
        }

        newsBot = new NewsBot(botConfig.getToken(), "TradingNewsBot");
        MessageSender sender = new TelegramMessageSender(newsBot);

        newsService = new NewsService(cachedParser, sender, langConfig, userSettingsDao);
        NewsBotHandlers handlers = new NewsBotHandlers(sender, langConfig, newsService);
        
        TelegramRouter router = new TelegramRouter(handlers, sender);
        router.setRestrictAccess(botConfig.isRestrictAccess());
        
        if (botConfig.getAllowedUsers() != null) {
            router.setAllowedUsers(Arrays.stream(botConfig.getAllowedUsers()).boxed().toList());
        }

        newsBot.setRouter(router);

        TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
        botsApi.registerBot(newsBot);
        log.info("NewsBot registered and started");
    }

    private void initScheduler(AppConfig appConfig, LangConfig langConfig, UserSettingsDao userSettingsDao) {
        AppConfig.BotConfig botConfig = appConfig.getBots().get("news");
        commandListener = new CommandListener(
        	    appConfig.getApp().getAdminFifoPath(),
        	    ConfigLoader.getInstance(),
        	    newsService
        	);
        	commandListener.start();
        if (botConfig == null || !botConfig.isEnabled()) return;

        scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "scheduler-thread");
            t.setDaemon(true);
            return t;
        });

        MessageSender sender = new TelegramMessageSender(newsBot);
        Set<String> highPairs = new HashSet<>(
            botConfig.getPairs() != null ? botConfig.getPairs() : List.of("EUR/USD", "GOLD")
        );

        NewsScheduler newsScheduler = new NewsScheduler(
            cachedParser, sender, langConfig, newsService, userSettingsDao, highPairs
        );

        long newsInterval = botConfig.getUpdateIntervalMin() > 0 ? botConfig.getUpdateIntervalMin() : 15;
        scheduler.scheduleWithFixedDelay(
            new SafeTask(newsScheduler::checkHighImportanceNews, "checkHighImportanceNews"),
            0, newsInterval, TimeUnit.MINUTES
        );
        log.info("Scheduled task 'checkHighImportanceNews' registered: delay {}m", newsInterval);

        int alertMinutesBefore = botConfig.getAlertMinutesBefore();
        scheduler.scheduleWithFixedDelay(
            new SafeTask(() -> newsScheduler.checkUpcomingHighNews(alertMinutesBefore), "checkUpcomingHighNews"),
            0, 1, TimeUnit.MINUTES
        );
        log.info("Scheduled task 'checkUpcomingHighNews' registered: alert {} min before, delay 1m", alertMinutesBefore);

        scheduler.scheduleWithFixedDelay(
            new SafeTask(newsScheduler::checkTradingSessions, "checkTradingSessions"),
            0, 1, TimeUnit.MINUTES
        );
        log.info("Scheduled task 'checkTradingSessions' registered: delay 1m");
    }

    private void applyTelegramProxy(AppConfig.ProxyConfig proxy) {
        if (proxy == null || !proxy.isEnabled()) {
            log.info("Telegram API will use direct connection");
            return;
        }

        ProxyType type = ProxyType.fromString(proxy.getType());
        if (type == ProxyType.SOCKS5) {
            System.setProperty("socksProxyHost", proxy.getHost());
            System.setProperty("socksProxyPort", String.valueOf(proxy.getPort()));
            log.info("Telegram API configured with SOCKS5 proxy: {}:{}", proxy.getHost(), proxy.getPort());
        } else {
            System.setProperty("https.proxyHost", proxy.getHost());
            System.setProperty("https.proxyPort", String.valueOf(proxy.getPort()));
            log.info("Telegram API configured with HTTP proxy: {}:{}", proxy.getHost(), proxy.getPort());
        }
    }

    public void stop() {
        if (!running) return;
        running = false;
        log.info("Application shutdown initiated");

        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (httpClient != null) httpClient.shutdown();
        if (dbManager != null) dbManager.close();
        if (commandListener != null) commandListener.stop();
        
        log.info("Application stopped successfully");
    }
}