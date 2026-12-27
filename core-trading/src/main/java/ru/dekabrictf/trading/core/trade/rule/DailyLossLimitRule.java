package ru.dekabrictf.trading.core.trade.rule;

import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

public class DailyLossLimitRule implements TradeRule {
    private final double maxDailyLoss; 

    public DailyLossLimitRule(double maxDailyLoss) {
        this.maxDailyLoss = maxDailyLoss;
    }

    @Override
    public CheckResult check(TradeContext context) {
        if (context.todayPnl() < -maxDailyLoss) {
            return CheckResult.blocked("Превышен дневной лимит убытка (" + context.todayPnl() + " / -" + maxDailyLoss + ")");
        }
        return CheckResult.ok();
    }
}