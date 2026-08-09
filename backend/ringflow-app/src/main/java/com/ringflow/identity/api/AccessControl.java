package com.ringflow.identity.api;

public interface AccessControl {

    AuthorizationDecision authorize(AuthorizationRequest request);
}
