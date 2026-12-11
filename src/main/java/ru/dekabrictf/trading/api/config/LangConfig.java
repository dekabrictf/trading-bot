package ru.dekabrictf.trading.api.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import java.util.Map;

@Data
public class LangConfig {
    private String locale = "ru";
    private Map<String, String> messages;
    private Map<String, String> buttons;
    private Map<String, String> emojis;

    @JsonProperty("news_categories")
    private Map<String, String> newsCategories;

    @JsonProperty("countries")
    private Map<String, String> countries;

    @JsonProperty("news_explanations")
    private Map<String, String> newsExplanations;
}