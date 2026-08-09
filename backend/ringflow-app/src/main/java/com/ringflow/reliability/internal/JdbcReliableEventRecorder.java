package com.ringflow.reliability.internal;

import com.ringflow.reliability.api.AuditEvent;
import com.ringflow.reliability.api.OutboxEvent;
import com.ringflow.reliability.api.ReliableEventRecorder;
import com.ringflow.sharedkernel.JdbcTime;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@Profile("!static-smoke")
class JdbcReliableEventRecorder implements ReliableEventRecorder {

    private final JdbcClient jdbcClient;

    JdbcReliableEventRecorder(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void record(AuditEvent auditEvent, List<OutboxEvent> outboxEvents) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Audit and outbox must be recorded inside the owner transaction");
        }
        jdbcClient.sql("""
                        INSERT INTO ringflow.audit_event (
                            id, tenant_id, project_id, actor_id, event_type, aggregate_type,
                            aggregate_id, outcome, correlation_id, payload, occurred_at
                        ) VALUES (
                            :id, :tenantId, :projectId, :actorId, :eventType, :aggregateType,
                            :aggregateId, :outcome, :correlationId, CAST(:payload AS jsonb), :occurredAt
                        )
                        """)
                .param("id", auditEvent.id())
                .param("tenantId", auditEvent.tenantId().value())
                .param("projectId", auditEvent.projectId() == null ? null : auditEvent.projectId().value())
                .param("actorId", auditEvent.actorId() == null ? null : auditEvent.actorId().value())
                .param("eventType", auditEvent.eventType())
                .param("aggregateType", auditEvent.aggregateType())
                .param("aggregateId", auditEvent.aggregateId())
                .param("outcome", auditEvent.outcome().name())
                .param("correlationId", auditEvent.correlationId().value())
                .param("payload", auditEvent.payloadJson())
                .param("occurredAt", JdbcTime.utc(auditEvent.occurredAt()))
                .update();

        for (var event : List.copyOf(outboxEvents)) {
            jdbcClient.sql("""
                            INSERT INTO ringflow.outbox_event (
                                id, tenant_id, event_type, aggregate_type, aggregate_id,
                                correlation_id, payload, available_at, created_at
                            ) VALUES (
                                :id, :tenantId, :eventType, :aggregateType, :aggregateId,
                                :correlationId, CAST(:payload AS jsonb), :availableAt, :createdAt
                            )
                            """)
                    .param("id", event.id())
                    .param("tenantId", event.tenantId().value())
                    .param("eventType", event.eventType())
                    .param("aggregateType", event.aggregateType())
                    .param("aggregateId", event.aggregateId())
                    .param("correlationId", event.correlationId().value())
                    .param("payload", event.payloadJson())
                    .param("availableAt", JdbcTime.utc(event.availableAt()))
                    .param("createdAt", JdbcTime.utc(event.createdAt()))
                    .update();
        }
    }
}
