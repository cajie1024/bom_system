package com.ringflow.bom.internal;

import com.ringflow.bom.api.AddOccurrenceCommand;
import com.ringflow.bom.api.BomCommandService;
import com.ringflow.bom.api.BomConflictException;
import com.ringflow.bom.api.CreateBomDraftCommand;
import com.ringflow.bom.api.PublishBomCommand;
import com.ringflow.bom.api.RemoveOccurrenceCommand;
import com.ringflow.bom.api.UpdateOccurrenceCommand;
import com.ringflow.identity.api.AccessControl;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.reliability.api.AuditEvent;
import com.ringflow.reliability.api.OutboxEvent;
import com.ringflow.reliability.api.ReliableEventRecorder;
import com.ringflow.sharedkernel.Version;
import com.ringflow.sharedkernel.JdbcTime;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcBomCommandService implements BomCommandService {

    private final JdbcClient jdbcClient;
    private final AccessControl accessControl;
    private final ReliableEventRecorder eventRecorder;
    private final Clock clock;

    JdbcBomCommandService(
            JdbcClient jdbcClient, AccessControl accessControl, ReliableEventRecorder eventRecorder, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.accessControl = accessControl;
        this.eventRecorder = eventRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public DraftResult createDraft(CreateBomDraftCommand command) {
        requireCapability(
                command.tenantId(), command.actorId(), command.projectId(), Capability.BOM_DRAFT_EDIT, "BOM_CREATE_FORBIDDEN");
        var nextVersion = jdbcClient.sql("""
                        SELECT COALESCE(MAX(version_number), 0) + 1
                        FROM ringflow.bom_version
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND build_id = :buildId
                        """)
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .query(Long.class)
                .single();
        var buildExists = jdbcClient.sql("""
                        SELECT COUNT(*) FROM ringflow.build
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND id = :buildId AND state = 'ACTIVE'
                        """)
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .query(Long.class)
                .single();
        if (buildExists == 0) throw new BomConflictException("BUILD_NOT_FOUND", "Build does not exist");
        if (command.basedOnVersionId() != null) {
            var baseExists = jdbcClient.sql("""
                            SELECT COUNT(*) FROM ringflow.bom_version
                            WHERE tenant_id = :tenantId AND project_id = :projectId
                              AND build_id = :buildId AND id = :baseId
                            """)
                    .param("tenantId", command.tenantId().value())
                    .param("projectId", command.projectId().value())
                    .param("buildId", command.buildId())
                    .param("baseId", command.basedOnVersionId())
                    .query(Long.class)
                    .single();
            if (baseExists == 0) {
                throw new BomConflictException("BOM_BASE_NOT_FOUND", "Base BOM version does not exist in this build");
            }
        }
        var id = UUID.randomUUID();
        var now = clock.instant();
        jdbcClient.sql("""
                        INSERT INTO ringflow.bom_version (
                            id, tenant_id, project_id, build_id, version_number, state,
                            based_on_version_id, row_version, created_by, created_at
                        ) VALUES (
                            :id, :tenantId, :projectId, :buildId, :versionNumber, 'DRAFT',
                            :basedOnVersionId, 1, :actorId, :now
                        )
                        """)
                .param("id", id)
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .param("versionNumber", nextVersion)
                .param("basedOnVersionId", command.basedOnVersionId())
                .param("actorId", command.actorId().value())
                .param("now", JdbcTime.utc(now))
                .update();
        recordChange(
                command.tenantId(), command.projectId(), command.actorId(), command.correlationId(),
                "BOM_DRAFT_CREATED", "BOM_VERSION", id.toString(), "{\"versionNumber\":" + nextVersion + "}", now);
        return new DraftResult(id, Math.toIntExact(nextVersion), new Version(1));
    }

    @Override
    @Transactional
    public AddOccurrenceResult addOccurrence(AddOccurrenceCommand command) {
        requireCapability(
                command.tenantId(), command.actorId(), command.projectId(), Capability.BOM_DRAFT_EDIT, "BOM_EDIT_FORBIDDEN");

        var version = jdbcClient.sql("""
                        SELECT state, row_version
                        FROM ringflow.bom_version
                        WHERE tenant_id = :tenantId AND project_id = :projectId
                          AND build_id = :buildId AND id = :bomVersionId
                        FOR UPDATE
                        """)
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .param("bomVersionId", command.bomVersionId())
                .query((row, ignored) -> new BomHeader(row.getString("state"), row.getLong("row_version")))
                .optional()
                .orElseThrow(() -> new BomConflictException("BOM_NOT_FOUND", "BOM version does not exist"));
        if (!"DRAFT".equals(version.state())) {
            throw new BomConflictException("BOM_PUBLISHED_IMMUTABLE", "Published BOM versions cannot be edited");
        }
        if (version.rowVersion() != command.baseVersion().value()) {
            throw new BomConflictException("BOM_VERSION_CONFLICT", "BOM base version is stale");
        }

        var occurrenceId = UUID.randomUUID();
        var parent = parent(command);
        var path = parent == null ? occurrenceId.toString() : parent.path() + "/" + occurrenceId;
        var depth = parent == null ? 0 : parent.depth() + 1;
        var now = clock.instant();

        jdbcClient.sql("""
                        INSERT INTO ringflow.bom_occurrence (
                            id, tenant_id, project_id, build_id, bom_version_id, parent_id,
                            occurrence_path, depth, part_ref, display_name, quantity, unit,
                            created_by, created_at, updated_at
                        ) VALUES (
                            :id, :tenantId, :projectId, :buildId, :bomVersionId, :parentId,
                            :path, :depth, :partRef, :displayName, :quantity, :unit,
                            :actorId, :now, :now
                        )
                        """)
                .param("id", occurrenceId)
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .param("bomVersionId", command.bomVersionId())
                .param("parentId", command.parentOccurrenceId())
                .param("path", path)
                .param("depth", depth)
                .param("partRef", command.partRef())
                .param("displayName", command.displayName())
                .param("quantity", command.quantity().value())
                .param("unit", command.quantity().unit())
                .param("actorId", command.actorId().value())
                .param("now", JdbcTime.utc(now))
                .update();

        jdbcClient.sql("""
                        UPDATE ringflow.bom_version
                        SET row_version = row_version + 1
                        WHERE id = :id AND row_version = :baseVersion
                        """)
                .param("id", command.bomVersionId())
                .param("baseVersion", command.baseVersion().value())
                .update();

        var payload = "{\"occurrenceId\":\"" + occurrenceId + "\",\"readiness\":\"INCOMPLETE\"}";
        eventRecorder.record(
                new AuditEvent(
                        UUID.randomUUID(),
                        command.tenantId(),
                        command.projectId(),
                        command.actorId(),
                        "BOM_OCCURRENCE_ADDED",
                        "BOM_VERSION",
                        command.bomVersionId().toString(),
                        AuditEvent.Outcome.SUCCEEDED,
                        command.correlationId(),
                        payload,
                        now),
                List.of(new OutboxEvent(
                        UUID.randomUUID(),
                        command.tenantId(),
                        "BomOccurrenceAdded",
                        "BOM_OCCURRENCE",
                        occurrenceId.toString(),
                        command.correlationId(),
                        payload,
                        now,
                        now)));

        return new AddOccurrenceResult(occurrenceId, new Version(version.rowVersion() + 1), "INCOMPLETE");
    }

    @Override
    @Transactional
    public MutationResult updateOccurrence(UpdateOccurrenceCommand command) {
        requireCapability(
                command.tenantId(), command.actorId(), command.projectId(), Capability.BOM_DRAFT_EDIT, "BOM_EDIT_FORBIDDEN");
        var header = lockDraft(
                command.tenantId().value(), command.projectId().value(), command.buildId(), command.bomVersionId(), command.bomVersion());
        if (command.displayName() == null || command.displayName().isBlank() || command.quantity().value().signum() <= 0) {
            throw new IllegalArgumentException("Occurrence name and positive quantity are required");
        }
        var updated = jdbcClient.sql("""
                        UPDATE ringflow.bom_occurrence
                        SET display_name = :displayName, quantity = :quantity, unit = :unit,
                            row_version = row_version + 1, updated_at = :now
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND build_id = :buildId
                          AND bom_version_id = :bomVersionId AND id = :occurrenceId
                          AND lifecycle = 'ACTIVE' AND row_version = :occurrenceVersion
                        """)
                .param("displayName", command.displayName())
                .param("quantity", command.quantity().value())
                .param("unit", command.quantity().unit())
                .param("now", JdbcTime.utc(clock.instant()))
                .param("tenantId", command.tenantId().value())
                .param("projectId", command.projectId().value())
                .param("buildId", command.buildId())
                .param("bomVersionId", command.bomVersionId())
                .param("occurrenceId", command.occurrenceId())
                .param("occurrenceVersion", command.occurrenceVersion().value())
                .update();
        if (updated != 1) throw new BomConflictException("BOM_OCCURRENCE_CONFLICT", "Occurrence version is stale");
        incrementHeader(command.bomVersionId(), header.rowVersion());
        var now = clock.instant();
        recordChange(
                command.tenantId(), command.projectId(), command.actorId(), command.correlationId(),
                "BOM_OCCURRENCE_UPDATED", "BOM_OCCURRENCE", command.occurrenceId().toString(), "{}", now);
        return new MutationResult(
                command.occurrenceId(), command.occurrenceVersion().next(), command.bomVersion().next());
    }

    @Override
    @Transactional
    public MutationResult removeOccurrence(RemoveOccurrenceCommand command) {
        requireCapability(
                command.tenantId(), command.actorId(), command.projectId(), Capability.BOM_DRAFT_EDIT, "BOM_EDIT_FORBIDDEN");
        var header = lockDraft(
                command.tenantId().value(), command.projectId().value(), command.buildId(), command.bomVersionId(), command.bomVersion());
        var children = jdbcClient.sql("""
                        SELECT COUNT(*) FROM ringflow.bom_occurrence
                        WHERE bom_version_id = :bomVersionId AND parent_id = :occurrenceId AND lifecycle = 'ACTIVE'
                        """)
                .param("bomVersionId", command.bomVersionId())
                .param("occurrenceId", command.occurrenceId())
                .query(Long.class)
                .single();
        if (children > 0) throw new BomConflictException("BOM_OCCURRENCE_HAS_CHILDREN", "Remove child occurrences first");
        var now = clock.instant();
        var updated = jdbcClient.sql("""
                        UPDATE ringflow.bom_occurrence
                        SET lifecycle = 'REMOVED', row_version = row_version + 1, updated_at = :now
                        WHERE tenant_id = :tenantId AND bom_version_id = :bomVersionId AND id = :occurrenceId
                          AND lifecycle = 'ACTIVE' AND row_version = :occurrenceVersion
                        """)
                .param("now", JdbcTime.utc(now))
                .param("tenantId", command.tenantId().value())
                .param("bomVersionId", command.bomVersionId())
                .param("occurrenceId", command.occurrenceId())
                .param("occurrenceVersion", command.occurrenceVersion().value())
                .update();
        if (updated != 1) throw new BomConflictException("BOM_OCCURRENCE_CONFLICT", "Occurrence version is stale");
        incrementHeader(command.bomVersionId(), header.rowVersion());
        recordChange(
                command.tenantId(), command.projectId(), command.actorId(), command.correlationId(),
                "BOM_OCCURRENCE_REMOVED", "BOM_OCCURRENCE", command.occurrenceId().toString(), "{}", now);
        return new MutationResult(
                command.occurrenceId(), command.occurrenceVersion().next(), command.bomVersion().next());
    }

    @Override
    @Transactional(readOnly = true)
    public ValidationResult validate(
            com.ringflow.sharedkernel.TenantId tenantId,
            com.ringflow.sharedkernel.ActorId actorId,
            com.ringflow.sharedkernel.ProjectId projectId,
            UUID buildId,
            UUID bomVersionId) {
        requireCapability(tenantId, actorId, projectId, Capability.BOM_VIEW, "BOM_VIEW_FORBIDDEN");
        var count = jdbcClient.sql("""
                        SELECT COUNT(*) FROM ringflow.bom_occurrence
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND build_id = :buildId
                          AND bom_version_id = :bomVersionId AND lifecycle = 'ACTIVE'
                        """)
                .param("tenantId", tenantId.value())
                .param("projectId", projectId.value())
                .param("buildId", buildId)
                .param("bomVersionId", bomVersionId)
                .query(Long.class)
                .single();
        var issues = new ArrayList<String>();
        if (count == 0) issues.add("BOM_EMPTY");
        return new ValidationResult(issues.isEmpty(), Math.toIntExact(count), issues);
    }

    @Override
    @Transactional
    public PublishResult publish(PublishBomCommand command) {
        requireCapability(
                command.tenantId(), command.actorId(), command.projectId(), Capability.BOM_DRAFT_PUBLISH, "BOM_PUBLISH_FORBIDDEN");
        var header = lockDraft(
                command.tenantId().value(), command.projectId().value(), command.buildId(), command.bomVersionId(), command.baseVersion());
        var validation = validate(
                command.tenantId(), command.actorId(), command.projectId(), command.buildId(), command.bomVersionId());
        if (!validation.valid()) throw new BomConflictException("BOM_VALIDATION_FAILED", "BOM validation failed");
        var now = clock.instant();
        jdbcClient.sql("""
                        UPDATE ringflow.bom_version
                        SET state = 'SUPERSEDED'
                        WHERE tenant_id = :tenantId AND build_id = :buildId AND state = 'PUBLISHED'
                        """)
                .param("tenantId", command.tenantId().value())
                .param("buildId", command.buildId())
                .update();
        jdbcClient.sql("""
                        UPDATE ringflow.bom_version
                        SET state = 'PUBLISHED', row_version = row_version + 1, published_at = :now
                        WHERE id = :id AND row_version = :baseVersion AND state = 'DRAFT'
                        """)
                .param("now", JdbcTime.utc(now))
                .param("id", command.bomVersionId())
                .param("baseVersion", header.rowVersion())
                .update();
        recordChange(
                command.tenantId(), command.projectId(), command.actorId(), command.correlationId(),
                "BOM_PUBLISHED", "BOM_VERSION", command.bomVersionId().toString(), "{}", now);
        return new PublishResult(command.bomVersionId(), header.versionNumber(), command.baseVersion().next(), "PUBLISHED");
    }

    private BomHeaderWithNumber lockDraft(
            UUID tenantId, UUID projectId, UUID buildId, UUID bomVersionId, Version baseVersion) {
        var header = jdbcClient.sql("""
                        SELECT state, row_version, version_number
                        FROM ringflow.bom_version
                        WHERE tenant_id = :tenantId AND project_id = :projectId
                          AND build_id = :buildId AND id = :bomVersionId
                        FOR UPDATE
                        """)
                .param("tenantId", tenantId)
                .param("projectId", projectId)
                .param("buildId", buildId)
                .param("bomVersionId", bomVersionId)
                .query((row, ignored) -> new BomHeaderWithNumber(
                        row.getString("state"), row.getLong("row_version"), row.getInt("version_number")))
                .optional()
                .orElseThrow(() -> new BomConflictException("BOM_NOT_FOUND", "BOM version does not exist"));
        if (!"DRAFT".equals(header.state())) {
            throw new BomConflictException("BOM_PUBLISHED_IMMUTABLE", "Published BOM versions cannot be edited");
        }
        if (header.rowVersion() != baseVersion.value()) {
            throw new BomConflictException("BOM_VERSION_CONFLICT", "BOM base version is stale");
        }
        return header;
    }

    private void incrementHeader(UUID bomVersionId, long baseVersion) {
        var updated = jdbcClient.sql("""
                        UPDATE ringflow.bom_version SET row_version = row_version + 1
                        WHERE id = :id AND row_version = :baseVersion
                        """)
                .param("id", bomVersionId)
                .param("baseVersion", baseVersion)
                .update();
        if (updated != 1) throw new BomConflictException("BOM_VERSION_CONFLICT", "BOM base version is stale");
    }

    private void requireCapability(
            com.ringflow.sharedkernel.TenantId tenantId,
            com.ringflow.sharedkernel.ActorId actorId,
            com.ringflow.sharedkernel.ProjectId projectId,
            Capability capability,
            String fallbackCode) {
        var decision = accessControl.authorize(
                new AuthorizationRequest(tenantId, actorId, projectId, capability, null, null));
        if (!decision.allowed()) {
            throw new com.ringflow.identity.api.ForbiddenOperationException(
                    decision.reasonCode() == null ? fallbackCode : decision.reasonCode(), "BOM operation is not allowed");
        }
    }

    private void recordChange(
            com.ringflow.sharedkernel.TenantId tenantId,
            com.ringflow.sharedkernel.ProjectId projectId,
            com.ringflow.sharedkernel.ActorId actorId,
            com.ringflow.sharedkernel.CorrelationId correlationId,
            String eventType,
            String aggregateType,
            String aggregateId,
            String payload,
            java.time.Instant now) {
        eventRecorder.record(
                new AuditEvent(
                        UUID.randomUUID(), tenantId, projectId, actorId, eventType, aggregateType, aggregateId,
                        AuditEvent.Outcome.SUCCEEDED, correlationId, payload, now),
                List.of(new OutboxEvent(
                        UUID.randomUUID(), tenantId, eventType, aggregateType, aggregateId,
                        correlationId, payload, now, now)));
    }

    private Parent parent(AddOccurrenceCommand command) {
        if (command.parentOccurrenceId() == null) return null;
        return jdbcClient.sql("""
                        SELECT occurrence_path, depth
                        FROM ringflow.bom_occurrence
                        WHERE tenant_id = :tenantId AND bom_version_id = :bomVersionId
                          AND id = :parentId AND lifecycle = 'ACTIVE'
                        """)
                .param("tenantId", command.tenantId().value())
                .param("bomVersionId", command.bomVersionId())
                .param("parentId", command.parentOccurrenceId())
                .query((row, ignored) -> new Parent(row.getString("occurrence_path"), row.getInt("depth")))
                .optional()
                .orElseThrow(() -> new BomConflictException("BOM_PARENT_NOT_FOUND", "Parent occurrence does not exist"));
    }

    private record BomHeader(String state, long rowVersion) {}

    private record BomHeaderWithNumber(String state, long rowVersion, int versionNumber) {}

    private record Parent(String path, int depth) {}
}
