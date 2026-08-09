package com.ringflow.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class SessionTokenHasher {

    String hash(String opaqueToken) {
        if (opaqueToken == null || opaqueToken.length() < 32) {
            throw new IllegalArgumentException("Opaque session token is missing or too short");
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(opaqueToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
