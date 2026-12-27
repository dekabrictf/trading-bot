package ru.dekabrictf.trading.core.trade.config;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.multibindings.Multibinder;
import ru.dekabrictf.trading.core.trade.rule.*;

public class TradeModule extends AbstractModule {

    @Override
    protected void configure() {
        Multibinder<TradeRule> ruleBinder = Multibinder.newSetBinder(binder(), TradeRule.class);
        ruleBinder.addBinding().to(FirstLossBlockRule.class);
    }

    @Provides
    TradeRule maxTradesPerDayRule() {
        return new MaxTradesPerDayRule(3); // TODO: вынести в конфиг
    }

    @Provides
    TradeRule dailyLossLimitRule() {
        return new DailyLossLimitRule(1500.0); // TODO: вынести в конфиг
    }

    @Provides
    TradeRule maxRiskPerTradeRule() {
        return new MaxRiskPerTradeRule(500.0); // TODO: вынести в конфиг
    }
}