package ru.dekabrictf.trading.core.trade.model;

public record TradeContext(
	    long chatId,
	    String pair,
	    double currentCapital,
	    int tradesTodayCount,
	    double todayPnl,
	    boolean isFirstTradeLoss,
	    double proposedBetSize
	) {}
