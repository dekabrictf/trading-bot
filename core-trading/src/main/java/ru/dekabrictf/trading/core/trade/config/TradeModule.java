package ru.dekabrictf.trading.core.trade.config;

import com.google.inject.AbstractModule;
import com.google.inject.multibindings.Multibinder;
import ru.dekabrictf.trading.core.trade.rule.*;

public class TradeModule extends AbstractModule {

    @Override
    protected void configure() {
        Multibinder<TradeRule> ruleBinder = Multibinder.newSetBinder(binder(), TradeRule.class);
        ruleBinder.addBinding().to(MaxTradesPerDayRule.class);
        ruleBinder.addBinding().to(FirstLossBlockRule.class);
        ruleBinder.addBinding().to(DailyLossLimitRule.class);
        ruleBinder.addBinding().to(MaxRiskPerTradeRule.class);
    }
}