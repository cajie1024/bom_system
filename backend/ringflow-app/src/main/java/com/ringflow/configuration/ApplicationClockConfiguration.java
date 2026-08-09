package com.ringflow.configuration;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ApplicationClockConfiguration {

    @Bean
    Clock ringflowClock() {
        return Clock.systemUTC();
    }
}
