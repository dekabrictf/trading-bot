package ru.dekabrictf.trading.core.trade.guard;

import java.util.Set;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import lombok.extern.slf4j.Slf4j;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;
import ru.dekabrictf.trading.core.trade.rule.TradeRule;

@Slf4j
@Singleton
public class TradeGuard {

    private final ImmutableSet<TradeRule> rules;

    @Inject
    public TradeGuard(Set<TradeRule> rules) {
        this.rules = ImmutableSet.copyOf(rules);
    }

    public CheckResult validate(TradeContext context) {
        for (TradeRule rule : rules) {
            CheckResult result = rule.check(context);
            if (!result.allowed()) {
                log.warn("Trade blocked for chat {}: {}", context.chatId(), result.reason());
                return result;
            }
        }
        return CheckResult.ok();
    }
}