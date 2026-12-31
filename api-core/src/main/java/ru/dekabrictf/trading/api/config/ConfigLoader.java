package ru.dekabrictf.trading.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Properties;

@Slf4j
public class ConfigLoader {

    private static volatile ConfigLoader instance;
    private final ObjectMapper mapper = new ObjectMapper();

    @Getter
    private volatile LangConfig langConfig;

    private ConfigLoader() {}

    public static ConfigLoader getInstance() {
        if (instance == null) {
            synchronized (ConfigLoader.class) {
                if (instance == null) {
                    instance = new ConfigLoader();
                }
            }
        }
        return instance;
    }

    public HikariConfig loadDatabase() {
        File file = new File("config/database.properties");
        if (!file.exists()) {
            throw new RuntimeException("database.properties not found at: " + file.getAbsolutePath());
        }
        Properties props = new Properties();
        try (Reader reader = new FileReader(file)) {
            props.load(reader);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load database.properties", e);
        }
        HikariConfig config = new HikariConfig(props);
        log.info("database.properties loaded: {}", config.getJdbcUrl());
        return config;
    }

    public LangConfig loadLang() {
        LangConfig cfg = readFromClasspath("lang.json", LangConfig.class);
        this.langConfig = cfg;
        log.info("lang.json loaded: locale={}, buttons={}",
            cfg.getLocale(), cfg.getButtons() == null ? 0 : cfg.getButtons().size());
        return cfg;
    }

    public AppConfig loadApp() {
        AppConfig cfg = readFromClasspath("config.json", AppConfig.class);
        validateApp(cfg);
        log.info("config.json loaded: bots={}, proxy={}",
            cfg.getBots().size(), cfg.getProxy() != null && cfg.getProxy().isEnabled());
        return cfg;
    }

    public LangConfig reloadLang() {
        synchronized (this) {
            File file = new File("lang.json");
            if (file.exists()) {
                try {
                    langConfig = mapper.readValue(file, LangConfig.class);
                    log.info("Lang reloaded from file: locale={}, keys={}",
                        langConfig.getLocale(),
                        langConfig.getMessages() == null ? 0 : langConfig.getMessages().size());
                    return langConfig;
                } catch (IOException e) {
                    log.warn("Failed to read lang.json from disk: {}", e.getMessage());
                }
            }
            langConfig = loadLang();
            log.info("Lang reloaded from classpath: locale={}", langConfig.getLocale());
            return langConfig;
        }
    }

    private void validateApp(AppConfig cfg) {
        if (cfg.getBots() == null || cfg.getBots().isEmpty()) {
            throw new IllegalStateException("config.json: bots section is empty");
        }
        cfg.getBots().forEach((name, bot) -> {
            if (bot.isEnabled()) {
                if (bot.getToken() == null || bot.getToken().isBlank()) {
                    throw new IllegalStateException("config.json: bots." + name + ".token is empty");
                }
            }
        });
    }

    private <T> T readFromClasspath(String fileName, Class<T> clazz) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (in == null) {
                throw new RuntimeException("File " + fileName + " not found in classpath");
            }
            return mapper.readValue(in, clazz);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + fileName, e);
        }
    }
}