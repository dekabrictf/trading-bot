package ru.dekabrictf.trading.core.trade.rule;

import org.junit.jupiter.api.Test;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FirstLossBlockRuleTest {

    private TradeContext context(boolean firstLoss) {
        return new TradeContext(12345L, "Si-12.24", 50000.0, 0, 0.0, firstLoss, 60.0);
    }

    @Test
    void shouldAllowWhenFirstTradeNotLoss() {
        FirstLossBlockRule rule = new FirstLossBlockRule();
        assertTrue(rule.check(context(false)).allowed());
    }

    @Test
    void shouldBlockWhenFirstTradeLoss() {
        FirstLossBlockRule rule = new FirstLossBlockRule();
        CheckResult result = rule.check(context(true));
        assertFalse(result.allowed());
    }
}