package com.ringflow.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SessionTokenHasherTest {

    private final SessionTokenHasher hasher = new SessionTokenHasher();

    @Test
    void hashes_opaque_token_without_retaining_it() {
        var token = "a-secure-opaque-session-token-with-entropy";
        var hash = hasher.hash(token);
        assertThat(hash).hasSize(64).doesNotContain(token);
        assertThat(hasher.hash(token)).isEqualTo(hash);
    }

    @Test
    void rejects_short_tokens() {
        assertThatThrownBy(() -> hasher.hash("short")).isInstanceOf(IllegalArgumentException.class);
    }
}
