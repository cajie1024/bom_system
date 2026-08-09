package com.ringflow.bom.internal;

import com.ringflow.bom.api.BomWorkspaceQuery;
import com.ringflow.identity.api.AccessControl;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ForbiddenOperationException;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Profile;

@Component
@Profile("!static-smoke")
class JdbcBomWorkspaceQuery implements BomWorkspaceQuery {

    private final JdbcClient jdbcClient;
    private final AccessControl accessControl;

    JdbcBomWorkspaceQuery(JdbcClient jdbcClient, AccessControl accessControl) {
        this.jdbcClient = jdbcClient;
        this.accessControl = accessControl;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Workspace> find(
            TenantId tenantId, ActorId actorId, ProjectId projectId, UUID buildId, UUID requestedBomVersionId) {
        var view = authorize(tenantId, actorId, projectId, Capability.BOM_VIEW);
        if (!view) throw new ForbiddenOperationException("BOM_VIEW_FORBIDDEN", "BOM access is not allowed");

        var header = findHeader(tenantId, projectId, buildId, requestedBomVersionId);
        if (header.isEmpty()) return Optional.empty();
        var value = header.orElseThrow();
        var occurrences = jdbcClient.sql("""
                        SELECT occurrence.id, occurrence.parent_id, occurrence.occurrence_path,
                               occurrence.depth, occurrence.part_ref, occurrence.display_name,
                               occurrence.quantity, occurrence.unit, occurrence.readiness,
                               occurrence.row_version,
                               EXISTS (
                                   SELECT 1 FROM ringflow.bom_occurrence child
                                   WHERE child.bom_version_id = occurrence.bom_version_id
                                     AND child.parent_id = occurrence.id AND child.lifecycle = 'ACTIVE'
                               ) AS has_children
                        FROM ringflow.bom_occurrence occurrence
                        WHERE occurrence.tenant_id = :tenantId
                          AND occurrence.bom_version_id = :bomVersionId
                          AND occurrence.lifecycle = 'ACTIVE'
                        ORDER BY occurrence.occurrence_path, occurrence.id
                        """)
                .param("tenantId", tenantId.value())
                .param("bomVersionId", value.bomVersionId())
                .query((row, ignored) -> new Occurrence(
                        row.getObject("id", UUID.class),
                        row.getObject("parent_id", UUID.class),
                        row.getString("occurrence_path"),
                        row.getInt("depth"),
                        row.getString("part_ref"),
                        row.getString("display_name"),
                        row.getBigDecimal("quantity"),
                        row.getString("unit"),
                        row.getString("readiness"),
                        row.getLong("row_version"),
                        row.getBoolean("has_children")))
                .list();
        var canEdit = "DRAFT".equals(value.state())
                && authorize(tenantId, actorId, projectId, Capability.BOM_DRAFT_EDIT);
        var canPublish = "DRAFT".equals(value.state())
                && authorize(tenantId, actorId, projectId, Capability.BOM_DRAFT_PUBLISH);
        return Optional.of(new Workspace(
                new Project(value.projectId(), value.projectName(), value.timezone()),
                new Build(value.buildId(), value.buildCode(), value.buildName(), value.targetDate()),
                new BomVersion(value.bomVersionId(), value.versionNumber(), value.state(), value.rowVersion()),
                occurrences,
                new Actions(canEdit, canPublish)));
    }

    private Optional<Header> findHeader(
            TenantId tenantId, ProjectId projectId, UUID buildId, UUID requestedBomVersionId) {
        var sql = requestedBomVersionId == null
                ? """
                  SELECT project.id AS project_id, project.name AS project_name, project.timezone,
                         build.id AS build_id, build.code AS build_code, build.name AS build_name, build.target_date,
                         version.id AS bom_version_id, version.version_number, version.state, version.row_version
                  FROM ringflow.project project
                  JOIN ringflow.build build ON build.project_id = project.id AND build.tenant_id = project.tenant_id
                  JOIN ringflow.bom_version version ON version.build_id = build.id AND version.tenant_id = build.tenant_id
                  WHERE project.tenant_id = :tenantId AND project.id = :projectId AND build.id = :buildId
                  ORDER BY CASE version.state WHEN 'DRAFT' THEN 0 WHEN 'PUBLISHED' THEN 1 ELSE 2 END,
                           version.version_number DESC
                  LIMIT 1
                  """
                : """
                  SELECT project.id AS project_id, project.name AS project_name, project.timezone,
                         build.id AS build_id, build.code AS build_code, build.name AS build_name, build.target_date,
                         version.id AS bom_version_id, version.version_number, version.state, version.row_version
                  FROM ringflow.project project
                  JOIN ringflow.build build ON build.project_id = project.id AND build.tenant_id = project.tenant_id
                  JOIN ringflow.bom_version version ON version.build_id = build.id AND version.tenant_id = build.tenant_id
                  WHERE project.tenant_id = :tenantId AND project.id = :projectId AND build.id = :buildId
                    AND version.id = :bomVersionId
                  """;
        var statement = jdbcClient.sql(sql)
                .param("tenantId", tenantId.value())
                .param("projectId", projectId.value())
                .param("buildId", buildId);
        if (requestedBomVersionId != null) statement = statement.param("bomVersionId", requestedBomVersionId);
        return statement.query((row, ignored) -> new Header(
                        row.getObject("project_id", UUID.class),
                        row.getString("project_name"),
                        row.getString("timezone"),
                        row.getObject("build_id", UUID.class),
                        row.getString("build_code"),
                        row.getString("build_name"),
                        row.getObject("target_date", java.time.LocalDate.class),
                        row.getObject("bom_version_id", UUID.class),
                        row.getInt("version_number"),
                        row.getString("state"),
                        row.getLong("row_version")))
                .optional();
    }

    private boolean authorize(TenantId tenantId, ActorId actorId, ProjectId projectId, Capability capability) {
        return accessControl
                .authorize(new AuthorizationRequest(tenantId, actorId, projectId, capability, null, null))
                .allowed();
    }

    private record Header(
            UUID projectId,
            String projectName,
            String timezone,
            UUID buildId,
            String buildCode,
            String buildName,
            java.time.LocalDate targetDate,
            UUID bomVersionId,
            int versionNumber,
            String state,
            long rowVersion) {}
}
