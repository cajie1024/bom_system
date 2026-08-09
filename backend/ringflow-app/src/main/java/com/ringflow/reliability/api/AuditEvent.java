package com.ringflow.reliability.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record AuditEvent(
        UUID id,
        TenantId tenantId,
        ProjectId projectId,
        ActorId actorId,
        String eventType,
        String aggregateType,
        String aggregateId,
        Outcome outcome,
        CorrelationId correlationId,
        String payloadJson,
        Instant occurredAt) {

    public AuditEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(aggregateType, "aggregateType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(payloadJson, "payloadJson");
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (eventType.isBlank() || aggregateType.isBlank() || aggregateId.isBlank()) {
            throw new IllegalArgumentException("Audit type and aggregate identity must not be blank");
        }
    }

    public enum Outcome {
        SUCCEEDED,
        DENIED,
        FAILED
    }
}
