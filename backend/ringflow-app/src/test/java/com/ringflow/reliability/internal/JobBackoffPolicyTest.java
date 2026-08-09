package com.ringflow.reliability.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JobBackoffPolicyTest {

    private final JobBackoffPolicy policy = new JobBackoffPolicy(Duration.ofSeconds(5), Duration.ofMinutes(1));

    @Test
    void doubles_delay_and_caps_it() {
        assertThat(policy.delayAfterAttempt(1)).isEqualTo(Duration.ofSeconds(5));
        assertThat(policy.delayAfterAttempt(2)).isEqualTo(Duration.ofSeconds(10));
        assertThat(policy.delayAfterAttempt(5)).isEqualTo(Duration.ofMinutes(1));
        assertThat(policy.delayAfterAttempt(100)).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void rejects_invalid_attempt() {
        assertThatThrownBy(() -> policy.delayAfterAttempt(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
