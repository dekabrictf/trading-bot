package ru.dekabrictf.trading.core.trade.rule;

import org.junit.jupiter.api.Test;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaxRiskPerTradeRuleTest {

    private TradeContext context(double betSize) {
        return new TradeContext(12345L, "Si-12.24", 50000.0, 0, 0.0, false, betSize);
    }

    @Test
    void shouldAllowWhenBetUnderLimit() {
        MaxRiskPerTradeRule rule = new MaxRiskPerTradeRule(500.0);
        assertTrue(rule.check(context(400.0)).allowed());
    }

    @Test
    void shouldBlockWhenBetExceedsLimit() {
        MaxRiskPerTradeRule rule = new MaxRiskPerTradeRule(500.0);
        CheckResult result = rule.check(context(600.0));
        assertFalse(result.allowed());
    }

    @Test
    void shouldAllowWhenBetEqualsLimit() {
        MaxRiskPerTradeRule rule = new MaxRiskPerTradeRule(500.0);
        assertTrue(rule.check(context(500.0)).allowed());
    }
}