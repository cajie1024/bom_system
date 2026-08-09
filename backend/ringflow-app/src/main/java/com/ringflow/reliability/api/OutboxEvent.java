package com.ringflow.reliability.api;

import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record OutboxEvent(
        UUID id,
        TenantId tenantId,
        String eventType,
        String aggregateType,
        String aggregateId,
        CorrelationId correlationId,
        String payloadJson,
        Instant availableAt,
        Instant createdAt) {

    public OutboxEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(aggregateType, "aggregateType");
        Objects.requireNonNull(aggregateId, "aggregateId");
        Objects.requireNonNull(correlationId, "correlationId");
        Objects.requireNonNull(payloadJson, "payloadJson");
        Objects.requireNonNull(availableAt, "availableAt");
        Objects.requireNonNull(createdAt, "createdAt");
        if (eventType.isBlank() || aggregateType.isBlank() || aggregateId.isBlank()) {
            throw new IllegalArgumentException("Outbox type and aggregate identity must not be blank");
        }
    }
}
