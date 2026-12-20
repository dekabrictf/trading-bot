package ru.dekabrictf.trading.api.config;

import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;

@Slf4j
public class ConfigLoader {

    private static volatile ConfigLoader instance;
    private final ObjectMapper mapper = new ObjectMapper();

    private ConfigLoader() {}
    
    @Getter
    private volatile LangConfig langConfig;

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

    public DatabaseConfig loadDatabase() {
        DatabaseConfig cfg = read("database.json", DatabaseConfig.class);
        if (cfg.getJdbcUrl() == null || cfg.getJdbcUrl().isBlank()) {
            throw new IllegalStateException("database.json: jdbcUrl пустой");
        }
        log.info("✅ database.json загружен: {}", cfg.getJdbcUrl());
        return cfg;
    }

    public LangConfig loadLang() {
        LangConfig cfg = read("lang.json", LangConfig.class);
        log.info("✅ lang.json загружен: locale={}, кнопок={}",
                cfg.getLocale(), cfg.getButtons() == null ? 0 : cfg.getButtons().size());
        return cfg;
    }

    public AppConfig loadApp() {
        AppConfig cfg = read("config.json", AppConfig.class);
        validateApp(cfg);
        log.info("✅ config.json загружен: ботов={}, proxy={}",
                cfg.getBots().size(), cfg.getProxy() != null && cfg.getProxy().isEnabled());
        return cfg;
    }

    private void validateApp(AppConfig cfg) {
        if (cfg.getBots() == null || cfg.getBots().isEmpty()) {
            throw new IllegalStateException("config.json: секция bots пуста");
        }
        cfg.getBots().forEach((name, bot) -> {
            if (bot.isEnabled()) {
                if (bot.getToken() == null || bot.getToken().isBlank()) {
                    throw new IllegalStateException("config.json: bots." + name + ".token пустой");
                }
            }
        });
    }

    private <T> T read(String fileName, Class<T> clazz) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (in == null) {
                throw new RuntimeException("Файл " + fileName + " не найден в src/main/resources");
            }
            return mapper.readValue(in, clazz);
        } catch (Exception e) {
            throw new RuntimeException("Ошибка чтения " + fileName, e);
        }
    }
    
    public LangConfig reloadLang() {
        synchronized (this) {
            java.io.File file = new java.io.File("lang.json");
            if (file.exists()) {
                try {
                    langConfig = mapper.readValue(file, LangConfig.class);
                    log.info("Lang reloaded from file: locale={}, keys={}", 
                        langConfig.getLocale(), langConfig.getMessages() == null ? 0 : langConfig.getMessages().size());
                    return langConfig;
                } catch (Exception e) {
                    log.warn("Failed to read lang.json from disk: {}", e.getMessage());
                }
            }
            langConfig = loadLang();
            log.info("Lang reloaded from classpath: locale={}", langConfig.getLocale());
            return langConfig;
        }
    }
}