package com.ringflow.identity.api;

import java.util.Optional;

public interface SessionIdentityResolver {

    Optional<RingFlowPrincipal> resolve(String opaqueToken);
}
