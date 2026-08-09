package com.ringflow.configuration;

import tools.jackson.databind.ObjectMapper;
import com.ringflow.web.ApiProblem;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;

@Configuration(proxyBeanMethods = false)
@Profile("!static-smoke")
class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SessionAuthenticationFilter authenticationFilter,
            CsrfCookieFilter csrfCookieFilter,
            ObjectMapper objectMapper)
            throws Exception {
        var csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/oauth/**", "/actuator/health/**", "/", "/index.html", "/assets/**", "/favicon.ico")
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> writeProblem(
                                objectMapper,
                                response,
                                401,
                                "IAM_UNAUTHENTICATED",
                                "Authentication required",
                                ApiProblem.RecoveryAction.SIGN_IN))
                        .accessDeniedHandler((request, response, exception) -> writeProblem(
                                objectMapper,
                                response,
                                403,
                                "IAM_FORBIDDEN",
                                "The operation is not allowed",
                                ApiProblem.RecoveryAction.NONE)))
                .addFilterBefore(authenticationFilter, AnonymousAuthenticationFilter.class)
                .addFilterAfter(csrfCookieFilter, CsrfFilter.class);
        return http.build();
    }

    private static void writeProblem(
            ObjectMapper objectMapper,
            HttpServletResponse response,
            int status,
            String code,
            String title,
            ApiProblem.RecoveryAction recoveryAction)
            throws IOException {
        var correlationId = UUID.randomUUID();
        var problem = new ApiProblem(
                URI.create("/problems/" + code.toLowerCase()),
                title,
                status,
                title,
                code,
                "iam." + code.toLowerCase(),
                List.of(),
                recoveryAction,
                correlationId);
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("X-Correlation-ID", correlationId.toString());
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
