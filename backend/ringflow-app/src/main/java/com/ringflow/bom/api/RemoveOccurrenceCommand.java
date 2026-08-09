package com.ringflow.bom.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.util.UUID;

public record RemoveOccurrenceCommand(
        TenantId tenantId,
        ActorId actorId,
        ProjectId projectId,
        UUID buildId,
        UUID bomVersionId,
        UUID occurrenceId,
        Version occurrenceVersion,
        Version bomVersion,
        CorrelationId correlationId) {}
