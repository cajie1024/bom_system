package com.ringflow.identity.internal;

import com.ringflow.identity.api.UnauthenticatedException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/session")
@Profile("!static-smoke")
class SessionController {

    static final String SESSION_COOKIE = "RINGFLOW_SESSION";

    private final SessionQuery sessionQuery;

    SessionController(SessionQuery sessionQuery) {
        this.sessionQuery = sessionQuery;
    }

    @GetMapping
    SessionProjection getSession(HttpServletRequest request) {
        var token = Arrays.stream(request.getCookies() == null ? new Cookie[0] : request.getCookies())
                .filter(cookie -> SESSION_COOKIE.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElseThrow(UnauthenticatedException::new);
        return sessionQuery.findByOpaqueToken(token);
    }
}
