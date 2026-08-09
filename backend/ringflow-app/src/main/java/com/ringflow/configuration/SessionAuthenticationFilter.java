package com.ringflow.configuration;

import com.ringflow.identity.api.SessionIdentityResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class SessionAuthenticationFilter extends OncePerRequestFilter {

    private static final String SESSION_COOKIE = "RINGFLOW_SESSION";
    private final ObjectProvider<SessionIdentityResolver> resolver;

    SessionAuthenticationFilter(ObjectProvider<SessionIdentityResolver> resolver) {
        this.resolver = resolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var token = Arrays.stream(request.getCookies() == null ? new Cookie[0] : request.getCookies())
                .filter(cookie -> SESSION_COOKIE.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst();
        var identityResolver = resolver.getIfAvailable();
        if (identityResolver != null) token.flatMap(identityResolver::resolve).ifPresent(principal -> {
            var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, java.util.List.of());
            SecurityContextHolder.getContext().setAuthentication(authentication);
        });
        chain.doFilter(request, response);
    }
}
