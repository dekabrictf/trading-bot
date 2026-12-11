package ru.dekabrictf.trading.api.exception;

@SuppressWarnings("serial")
public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException(String message) {
        super(message);
    }
}