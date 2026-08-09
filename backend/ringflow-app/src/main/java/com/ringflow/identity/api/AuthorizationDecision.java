package com.ringflow.identity.api;

import java.util.Set;

public record AuthorizationDecision(boolean allowed, String reasonCode, Set<String> allowedFields) {

    public AuthorizationDecision {
        allowedFields = Set.copyOf(allowedFields);
    }

    public static AuthorizationDecision allow(Set<String> fields) {
        return new AuthorizationDecision(true, "ALLOWED", fields);
    }

    public static AuthorizationDecision deny(String reasonCode) {
        return new AuthorizationDecision(false, reasonCode, Set.of());
    }
}
