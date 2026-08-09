package com.ringflow.bom.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.UUID;

public record CreateBomDraftCommand(
        TenantId tenantId,
        ActorId actorId,
        ProjectId projectId,
        UUID buildId,
        UUID basedOnVersionId,
        CorrelationId correlationId) {}
