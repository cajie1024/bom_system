package com.ringflow.identity.internal;

import java.net.URI;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile({"local", "integration"})
class LocalLoginController {

    private final LocalSessionIssuer issuer;

    LocalLoginController(LocalSessionIssuer issuer) {
        this.issuer = issuer;
    }

    @GetMapping("/oauth/feishu/login")
    ResponseEntity<Void> login(
            @RequestParam(defaultValue = "/") String returnTo,
            @RequestParam(defaultValue = "rd-leader") String persona) {
        var sessionCookie = ResponseCookie.from("RINGFLOW_SESSION", issuer.issue(persona))
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/")
                .maxAge(java.time.Duration.ofHours(8))
                .build();
        return ResponseEntity.status(302)
                .header(HttpHeaders.SET_COOKIE, sessionCookie.toString())
                .location(URI.create(safeReturnTo(returnTo)))
                .build();
    }

    private String safeReturnTo(String candidate) {
        if (candidate == null || candidate.isBlank() || candidate.length() > 1200) return "/";
        if (!candidate.startsWith("/") || candidate.startsWith("//") || candidate.contains("\\")) return "/";
        return candidate;
    }
}
