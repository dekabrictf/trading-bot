package ru.dekabrictf.trading.core.trade.rule;

import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

public class MaxTradesPerDayRule implements TradeRule {

    private final int maxTrades;

    public MaxTradesPerDayRule(int maxTrades) {
        this.maxTrades = maxTrades;
    }

    @Override
    public CheckResult check(TradeContext context) {
        if (context.tradesTodayCount() >= maxTrades) {
            return CheckResult.blocked(
                "Превышен лимит сделок за день (" + context.tradesTodayCount() + "/" + maxTrades + ")"
            );
        }
        return CheckResult.ok();
    }
}