package com.ringflow.identity.api;

public final class UnauthenticatedException extends RuntimeException {

    public UnauthenticatedException() {
        super("An active RingFlow session is required");
    }
}
