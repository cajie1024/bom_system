package com.ringflow.reliability.internal;

import java.time.Duration;

final class JobBackoffPolicy {

    private final Duration initialDelay;
    private final Duration maximumDelay;

    JobBackoffPolicy(Duration initialDelay, Duration maximumDelay) {
        if (initialDelay.isNegative() || initialDelay.isZero() || maximumDelay.compareTo(initialDelay) < 0) {
            throw new IllegalArgumentException("Backoff durations are invalid");
        }
        this.initialDelay = initialDelay;
        this.maximumDelay = maximumDelay;
    }

    Duration delayAfterAttempt(int attempt) {
        if (attempt < 1) {
            throw new IllegalArgumentException("attempt must be positive");
        }
        long multiplier = 1L << Math.min(attempt - 1, 30);
        try {
            var calculated = initialDelay.multipliedBy(multiplier);
            return calculated.compareTo(maximumDelay) > 0 ? maximumDelay : calculated;
        } catch (ArithmeticException ignored) {
            return maximumDelay;
        }
    }
}
