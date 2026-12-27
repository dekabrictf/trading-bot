package ru.dekabrictf.trading.core.trade.rule;

import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

public class MaxRiskPerTradeRule implements TradeRule {
    private final double maxRiskAmount; 

    public MaxRiskPerTradeRule(double maxRiskAmount) {
        this.maxRiskAmount = maxRiskAmount;
    }

    @Override
    public CheckResult check(TradeContext context) {
        if (context.proposedBetSize() > maxRiskAmount) {
            return CheckResult.blocked("Размер ставки превышает лимит риска (" + context.proposedBetSize() + " > " + maxRiskAmount + ")");
        }
        return CheckResult.ok();
    }
}