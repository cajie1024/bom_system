package com.ringflow.configuration;

import java.util.Set;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
class ProductionProfileGuard implements ApplicationRunner {

    private static final Set<String> FORBIDDEN_PRODUCTION_PROFILES = Set.of("local", "integration", "static-smoke");
    private final Environment environment;

    ProductionProfileGuard(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        validate();
    }

    void validate() {
        if (!environment.acceptsProfiles(Profiles.of("production"))) {
            return;
        }
        for (var forbidden : FORBIDDEN_PRODUCTION_PROFILES) {
            if (environment.acceptsProfiles(Profiles.of(forbidden))) {
                throw new IllegalStateException("Production cannot be combined with the " + forbidden + " profile");
            }
        }
        var feishuMode = environment.getProperty("ringflow.feishu.mode");
        if (!"live".equals(feishuMode)) {
            throw new IllegalStateException("Production requires ringflow.feishu.mode=live");
        }
    }
}
