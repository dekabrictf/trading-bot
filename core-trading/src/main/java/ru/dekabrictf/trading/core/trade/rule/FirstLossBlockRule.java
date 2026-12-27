package ru.dekabrictf.trading.core.trade.rule;

import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

public class FirstLossBlockRule implements TradeRule {
    @Override
    public CheckResult check(TradeContext context) {
        if (context.isFirstTradeLoss()) {
            return CheckResult.blocked("Первая сделка дня убыточная. Торговля остановлена до завтра.");
        }
        return CheckResult.ok();
    }
}
