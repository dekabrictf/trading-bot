package ru.dekabrictf.trading;

import java.net.Proxy;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import com.zaxxer.hikari.HikariConfig;

import lombok.extern.slf4j.Slf4j;

import ru.dekabrictf.trading.api.config.AppConfig;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.api.database.DatabaseManager;
import ru.dekabrictf.trading.api.enums.ProxyType;
import ru.dekabrictf.trading.api.http.HttpClientManager;
import ru.dekabrictf.trading.api.model.NewsItem;
import ru.dekabrictf.trading.api.parser.CachedForexFactoryParser;
import ru.dekabrictf.trading.api.parser.ForexFactoryParser;
import ru.dekabrictf.trading.api.proxy.CheckHostConnectivityChecker;
import ru.dekabrictf.trading.api.proxy.ProxyInfo;
import ru.dekabrictf.trading.api.proxy.ProxyManager;
import ru.dekabrictf.trading.api.proxy.ProxyProvider;
import ru.dekabrictf.trading.api.proxy.ProxyStatus;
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

@Slf4j
public class Application {

    private DatabaseManager dbManager;
    private HttpClientManager httpClient;
    private CachedForexFactoryParser cachedParser;
    private NewsService newsService;
    private NewsBot newsBot;
    private ScheduledExecutorService scheduler;
    private boolean running;
    private ProxyProvider proxyProvider;

    public void start() {
        try {
            log.info("Application start initiated");

            ConfigLoader loader = ConfigLoader.getInstance();
            AppConfig appConfig = loader.loadApp();
            LangConfig langConfig = loader.loadLang();

            log.info("Starting {} v{} (environment: {})",
                appConfig.getApp().getName(),
                appConfig.getApp().getVersion(),
                appConfig.getApp().getEnvironment());

            initDatabase(loader);
            initHttpClient(appConfig);
            initNewsBot(appConfig, langConfig);
            initScheduler(appConfig, langConfig);

            running = true;
            log.info("Application started successfully");
        } catch (Exception e) {
            log.error("Critical error during application startup", e);
            stop();
            System.exit(1);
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

        log.info("Application stopped successfully");
    }

    private void initDatabase(ConfigLoader loader) throws Exception {
        HikariConfig dbConfig = loader.loadDatabase();
        dbManager = new DatabaseManager(dbConfig);
        dbManager.createTablesIfNotExist(NewsItem.class);
        dbManager.createTablesIfNotExist(UserSettings.class);
    }

    private void initHttpClient(AppConfig appConfig) {
        HttpClientManager.Builder builder = HttpClientManager.builder()
            .maxRetries(3)
            .userAgent("TradingCore/1.0");

        List<AppConfig.ProxyConfig> proxyList = appConfig.getProxies();
        if (proxyList != null && !proxyList.isEmpty()) {
            List<ProxyInfo> infos = proxyList.stream()
                .map(p -> new ProxyInfo(
                    p.getHost(),
                    p.getPort(),
                    "SOCKS5".equalsIgnoreCase(p.getType()) ? Proxy.Type.SOCKS : Proxy.Type.HTTP,
                    ProxyStatus.UNKNOWN))
                .toList();

            proxyProvider = new ProxyManager(infos, new CheckHostConnectivityChecker());
            proxyProvider.refresh();
            builder.proxyProvider(proxyProvider);
            log.info("HTTP client: dynamic proxy ({} proxies, active={})",
                infos.size(), proxyProvider.isActive());
        } else {
            AppConfig.ProxyConfig proxy = appConfig.getProxy();
            if (proxy != null && proxy.isEnabled()) {
                builder.proxy(proxy.getHost(), proxy.getPort(), ProxyType.fromString(proxy.getType()));
                log.info("HTTP client configured with static {} proxy", proxy.getType());
            } else {
                log.info("HTTP client configured for direct connection");
            }
        }

        httpClient = builder.build();
        ForexFactoryParser realParser = new ForexFactoryParser(httpClient);
        cachedParser = new CachedForexFactoryParser(realParser, 10);
    }

    @SuppressWarnings("unused")
	private void initNewsBot(AppConfig appConfig, LangConfig langConfig) throws Exception {
        AppConfig.BotConfig botConfig = getNewsBotConfig(appConfig);
        if (botConfig == null) return;

        newsBot = new NewsBot(botConfig.getToken(), "TradingNewsBot");
        MessageSender sender = new TelegramMessageSender(newsBot);

        UserSettingsDao userSettingsDao = new UserSettingsDao(dbManager.getDataSource());
        newsService = new NewsService(cachedParser, sender, langConfig, dbManager.getDataSource());
        NewsBotHandlers handlers = new NewsBotHandlers(sender, langConfig, newsService);

        TelegramRouter router = new TelegramRouter(handlers, sender);
        router.setRestrictAccess(botConfig.isRestrictAccess());
        router.setAdminChatId(appConfig.getAdminChatId());
        router.setLangConfig(langConfig); 
        if (botConfig.getAllowedUsers() != null) {
            router.setAllowedUsers(Arrays.stream(botConfig.getAllowedUsers()).boxed().toList());
        }
        newsBot.setRouter(router);

        TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
        botsApi.registerBot(newsBot);
        log.info("NewsBot registered and started");
    }

    private void initScheduler(AppConfig appConfig, LangConfig langConfig) throws SQLException {
        AppConfig.BotConfig botConfig = getNewsBotConfig(appConfig);
        if (botConfig == null) return;

        scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "scheduler-thread");
            t.setDaemon(true);
            return t;
        });

        MessageSender sender = new TelegramMessageSender(newsBot);
        Long adminChatId = appConfig.getAdminChatId();
        UserSettingsDao userSettingsDao = new UserSettingsDao(dbManager.getDataSource());
        Set<String> highPairs = new HashSet<>(
            botConfig.getPairs() != null ? botConfig.getPairs() : List.of("EUR/USD", "GOLD")
        );

        NewsScheduler newsScheduler = new NewsScheduler(
            cachedParser, sender, langConfig, newsService, userSettingsDao, highPairs
        );

        long newsInterval = botConfig.getUpdateIntervalMin() > 0 ? botConfig.getUpdateIntervalMin() : 15;
        scheduler.scheduleWithFixedDelay(
            new SafeTask(newsScheduler::checkHighImportanceNews, "checkHighImportanceNews", sender, adminChatId),
            0, newsInterval, TimeUnit.MINUTES
        );

        int alertMinutesBefore = botConfig.getAlertMinutesBefore();
        scheduler.scheduleWithFixedDelay(
            new SafeTask(() -> newsScheduler.checkUpcomingHighNews(alertMinutesBefore), "checkUpcomingHighNews", sender, adminChatId),
            0, 1, TimeUnit.MINUTES
        );

        scheduler.scheduleWithFixedDelay(
            new SafeTask(newsScheduler::checkTradingSessions, "checkTradingSessions", sender, adminChatId),
            0, 1, TimeUnit.MINUTES
        );
        
        if (proxyProvider != null) {
            scheduler.scheduleWithFixedDelay(() -> {
                try { proxyProvider.refresh(); }
                catch (Exception e) { log.error("proxy refresh failed", e); }
            }, 5, 5, TimeUnit.MINUTES);
        }

        log.info("Scheduler registered: news {}m, alerts {}m, sessions 1m", newsInterval, alertMinutesBefore);
    }

    private AppConfig.BotConfig getNewsBotConfig(AppConfig appConfig) {
        AppConfig.BotConfig config = appConfig.getBots().get("news");
        if (config == null || !config.isEnabled()) {
            log.warn("News bot is disabled in config.json");
            return null;
        }
        return config;
    }
}