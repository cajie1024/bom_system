package com.ringflow.identity.internal;

interface SessionQuery {

    SessionProjection findByOpaqueToken(String opaqueToken);
}
