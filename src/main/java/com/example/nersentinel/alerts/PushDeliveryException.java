package com.example.nersentinel.alerts;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** A sanitized FCM response failure. Never stores response bodies or tokens. */
final class PushDeliveryException extends Exception {
    private final boolean retryable;
    private final long retryAfterMillis;

    private PushDeliveryException(int status, boolean retryable, long retryAfterMillis) {
        super("FCM HTTP " + status);
        this.retryable = retryable;
        this.retryAfterMillis = retryAfterMillis;
    }

    static PushDeliveryException forStatus(int status, String retryAfter, long now) {
        boolean transientFailure = status == 408 || status == 429 || status >= 500 && status <= 599;
        return new PushDeliveryException(status, transientFailure, parseRetryAfter(retryAfter, now));
    }

    private static long parseRetryAfter(String value, long now) {
        if (value == null || value.isBlank()) return 0;
        long delay;
        try {
            long seconds = Long.parseLong(value.strip());
            delay = seconds <= 0 ? 0 : Math.min(seconds, 86400) * 1000;
        } catch (NumberFormatException invalidSeconds) {
            try {
                long target = ZonedDateTime.parse(value.strip(), DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant().toEpochMilli();
                delay = target <= now ? 0 : Math.min(target - now, 86_400_000L);
            } catch (DateTimeParseException | ArithmeticException invalidDate) {
                return 0;
            }
        }
        return delay;
    }

    boolean retryable() { return retryable; }
    long retryAfterMillis() { return retryAfterMillis; }

    static long retryDelay(int attempt, long retryAfterMillis) {
        long backoff = Math.min(3_600_000L, 60_000L << Math.min(6, Math.max(0, attempt - 1)));
        return Math.max(backoff, Math.min(86_400_000L, Math.max(0, retryAfterMillis)));
    }
}
