package ru.dekabrictf.trading.core.trade.guard;

import org.junit.jupiter.api.Test;
import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;
import ru.dekabrictf.trading.core.trade.rule.*;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeGuardTest {

	private TradeGuard createGuard() {
	    return new TradeGuard(Set.of(
	        new MaxTradesPerDayRule(3),
	        new FirstLossBlockRule(),
	        new DailyLossLimitRule(1500.0),
	        new MaxRiskPerTradeRule(500.0)
	    ));
	}

    @Test
    void shouldAllowTradeWhenAllRulesPass() {
        TradeGuard guard = createGuard();
    
        TradeContext ctx = new TradeContext(1L, "Si", 50000.0, 2, -500.0, false, 100.0);
        
        assertTrue(guard.validate(ctx).allowed());
    }

    @Test
    void shouldBlockTradeWhenLimitReached() {
        TradeGuard guard = createGuard();

        TradeContext ctx = new TradeContext(1L, "Si", 50000.0, 3, 0.0, false, 100.0);
        CheckResult result = guard.validate(ctx);
        
        assertFalse(result.allowed());
    }

    @Test
    void shouldBlockTradeWhenFirstLoss() {
        TradeGuard guard = createGuard();
        
        TradeContext ctx = new TradeContext(1L, "Si", 50000.0, 0, 0.0, true, 100.0);
        CheckResult result = guard.validate(ctx);
        
        assertFalse(result.allowed());
    }
}