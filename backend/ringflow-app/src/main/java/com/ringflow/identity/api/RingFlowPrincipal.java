package com.ringflow.identity.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.TenantId;
import java.util.Objects;

public record RingFlowPrincipal(TenantId tenantId, ActorId actorId, long permissionVersion) {

    public RingFlowPrincipal {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(actorId, "actorId");
        if (permissionVersion < 1) throw new IllegalArgumentException("permissionVersion must be positive");
    }
}
