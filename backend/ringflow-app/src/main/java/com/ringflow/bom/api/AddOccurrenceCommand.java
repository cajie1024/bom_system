package com.ringflow.bom.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.Quantity;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.util.Objects;
import java.util.UUID;

public record AddOccurrenceCommand(
        TenantId tenantId,
        ActorId actorId,
        ProjectId projectId,
        UUID buildId,
        UUID bomVersionId,
        UUID parentOccurrenceId,
        String partRef,
        String displayName,
        Quantity quantity,
        Version baseVersion,
        CorrelationId correlationId) {

    public AddOccurrenceCommand {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(buildId, "buildId");
        Objects.requireNonNull(bomVersionId, "bomVersionId");
        Objects.requireNonNull(partRef, "partRef");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(baseVersion, "baseVersion");
        Objects.requireNonNull(correlationId, "correlationId");
        if (partRef.isBlank() || displayName.isBlank() || quantity.value().signum() <= 0) {
            throw new IllegalArgumentException("Occurrence part, name and positive quantity are required");
        }
    }
}
