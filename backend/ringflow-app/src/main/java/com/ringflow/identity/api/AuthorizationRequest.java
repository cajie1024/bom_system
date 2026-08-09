package com.ringflow.identity.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.Objects;

public record AuthorizationRequest(
        TenantId tenantId,
        ActorId actorId,
        ProjectId projectId,
        Capability capability,
        ActorId subjectActorId,
        String requiredProfessionalScope) {

    public AuthorizationRequest {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(capability, "capability");
    }
}
