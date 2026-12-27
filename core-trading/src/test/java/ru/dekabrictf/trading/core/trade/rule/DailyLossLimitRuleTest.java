package ru.dekabrictf.trading.core.trade.rule;

import org.junit.jupiter.api.Test;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyLossLimitRuleTest {

    private TradeContext context(double pnl) {
        return new TradeContext(12345L, "Si-12.24", 50000.0, 0, pnl, false, 60.0);
    }

    @Test
    void shouldAllowWhenLossUnderLimit() {
        DailyLossLimitRule rule = new DailyLossLimitRule(1500.0);
        assertTrue(rule.check(context(-1000.0)).allowed()); 
    }

    @Test
    void shouldBlockWhenLossExceedsLimit() {
        DailyLossLimitRule rule = new DailyLossLimitRule(1500.0);
        CheckResult result = rule.check(context(-2000.0)); 
        assertFalse(result.allowed());
    }

    @Test
    void shouldAllowWhenProfit() {
        DailyLossLimitRule rule = new DailyLossLimitRule(1500.0);
        assertTrue(rule.check(context(500.0)).allowed());
    }
}