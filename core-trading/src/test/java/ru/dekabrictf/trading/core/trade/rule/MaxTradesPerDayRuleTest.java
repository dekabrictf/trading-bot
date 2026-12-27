package ru.dekabrictf.trading.core.trade.rule;

import org.junit.jupiter.api.Test;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaxTradesPerDayRuleTest {

    private TradeContext contextWithTrades(int tradesCount) {
        return new TradeContext(
            12345L,          
            "Si-12.24",      
            50000.0,       
            tradesCount,    
            0.0,             
            false,           
            60.0             
        );
    }

    @Test
    void shouldAllowTradeWhenUnderLimit() {
        MaxTradesPerDayRule rule = new MaxTradesPerDayRule(3);
        TradeContext context = contextWithTrades(2); 

        CheckResult result = rule.check(context);

        assertTrue(result.allowed(), "Сделка должна быть разрешена");
    }

    @Test
    void shouldBlockTradeWhenLimitReached() {
        MaxTradesPerDayRule rule = new MaxTradesPerDayRule(3);
        TradeContext context = contextWithTrades(3); 

        CheckResult result = rule.check(context);

        assertFalse(result.allowed(), "Сделка должна быть заблокирована");
    }
}