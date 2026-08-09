package com.ringflow.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SpaResourceConfigurationTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "projects/one/bom", "/projects/one/risk"})
    void accepts_frontend_deep_links(String path) {
        assertThat(SpaResourceConfiguration.isSpaRoute(path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"api/v1/session", "oauth/callback", "actuator/health", "assets/index.js"})
    void rejects_server_and_asset_paths(String path) {
        assertThat(SpaResourceConfiguration.isSpaRoute(path)).isFalse();
    }
}
