package ru.dekabrictf.trading.api.admin;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.api.config.ConfigLoader;
import ru.dekabrictf.trading.api.config.LangConfig;
import ru.dekabrictf.trading.bots.news.NewsService;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

@Slf4j
public class CommandListener {

    private final String fifoPath;
    private final ConfigLoader configLoader;
    private final NewsService newsService;
    private volatile boolean running;
    private Thread thread;

    public CommandListener(String fifoPath, ConfigLoader configLoader, NewsService newsService) {
        this.fifoPath = fifoPath;
        this.configLoader = configLoader;
        this.newsService = newsService;
    }

    public void start() {
        File fifo = new File(fifoPath);
        if (!fifo.exists()) {
            log.error("FIFO not found at {}. Create it: mkfifo {}", fifoPath, fifoPath);
            return;
        }
        running = true;
        thread = new Thread(this::listen, "admin-fifo");
        thread.setDaemon(true);
        thread.start();
        log.info("Command listener started on {}", fifoPath);
    }

    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }

    private void listen() {
        while (running) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(fifoPath), StandardCharsets.UTF_8))) {
                String line;
                while (running && (line = br.readLine()) != null) {
                    handle(line.trim());
                }
            } catch (IOException e) {
                if (running) {
                    log.warn("FIFO read error: {}", e.getMessage());
                    sleep(1000);
                }
            }
        }
    }

    private void handle(String cmd) {
        log.info("Admin command: {}", cmd);
        switch (cmd) {
            case "reload lang" -> {
                LangConfig newLang = configLoader.reloadLang();
                newsService.setLang(newLang);
                log.info("Lang reloaded via terminal: locale={}", newLang.getLocale());
            }
            case "status" -> {
                LangConfig lang = configLoader.getLangConfig();
                log.info("Status: locale={}, keys={}",
                    lang == null ? "null" : lang.getLocale(),
                    lang == null || lang.getMessages() == null ? 0 : lang.getMessages().size());
            }
            default -> log.warn("Unknown admin command: {}", cmd);
        }
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}