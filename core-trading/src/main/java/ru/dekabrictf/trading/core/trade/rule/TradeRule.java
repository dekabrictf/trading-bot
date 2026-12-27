package ru.dekabrictf.trading.core.trade.rule;

import ru.dekabrictf.trading.core.trade.model.CheckResult;
import ru.dekabrictf.trading.core.trade.model.TradeContext;

public interface TradeRule {
    CheckResult check(TradeContext context);
}