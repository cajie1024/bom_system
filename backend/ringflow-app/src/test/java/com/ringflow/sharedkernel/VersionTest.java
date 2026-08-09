package com.ringflow.sharedkernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class VersionTest {

    @Test
    void increments_without_mutating_the_current_value() {
        var current = new Version(7);

        assertThat(current.next()).isEqualTo(new Version(8));
        assertThat(current).isEqualTo(new Version(7));
    }

    @Test
    void rejects_non_positive_versions() {
        assertThatThrownBy(() -> new Version(0)).isInstanceOf(IllegalArgumentException.class);
    }
}

