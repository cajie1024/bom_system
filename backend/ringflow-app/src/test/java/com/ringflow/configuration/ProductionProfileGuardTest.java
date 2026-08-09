package com.ringflow.configuration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionProfileGuardTest {

    @Test
    void rejects_fake_adapter_in_production() {
        var environment = new MockEnvironment().withProperty("ringflow.feishu.mode", "fake");
        environment.setActiveProfiles("production");
        assertThatThrownBy(() -> new ProductionProfileGuard(environment).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mode=live");
    }

    @Test
    void accepts_live_adapter_in_production() {
        var environment = new MockEnvironment().withProperty("ringflow.feishu.mode", "live");
        environment.setActiveProfiles("production");
        assertThatCode(() -> new ProductionProfileGuard(environment).validate()).doesNotThrowAnyException();
    }
}
