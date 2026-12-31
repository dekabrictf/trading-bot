package ru.dekabrictf.trading.api.finance;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class TickerNormalizer {
    
    public static final String GOLD = "GOLD";
    public static final String SILVER = "SILVER";

    private static final Map<String, String> ALIASES = Map.ofEntries(

        Map.entry("XAU", GOLD),
        Map.entry("XAG", SILVER),
        Map.entry("UK", "GBP"),
        Map.entry("US", "USD"),
        Map.entry("EU", "EUR"),

        Map.entry("GLDRUBF", GOLD),
        Map.entry("SI", "USD"),
        Map.entry("ED", "EUR"),
        Map.entry("BR", "BRENT"),
        Map.entry("NG", "NATGAS"),
        Map.entry("RI", "RTS")
    );

    private TickerNormalizer() {}

    public static String normalize(String ticker) {
        if (ticker == null) return "";
        String upper = ticker.trim().toUpperCase();
        return ALIASES.getOrDefault(upper, upper);
    }

    public static List<String> parsePairAssets(String pair) {
        if (pair == null || pair.isBlank()) return List.of();
        return Arrays.stream(pair.split("/"))
                     .map(TickerNormalizer::normalize)
                     .filter(s -> !s.isEmpty())
                     .collect(Collectors.toList());
    }
}