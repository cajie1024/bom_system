package com.ringflow.project.internal;

import com.ringflow.identity.api.AccessControl;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.project.api.ProjectContext;
import com.ringflow.project.api.ProjectContextQuery;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcProjectContextQuery implements ProjectContextQuery {

    private final JdbcClient jdbcClient;
    private final AccessControl accessControl;

    JdbcProjectContextQuery(JdbcClient jdbcClient, AccessControl accessControl) {
        this.jdbcClient = jdbcClient;
        this.accessControl = accessControl;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProjectContext> find(TenantId tenantId, ActorId actorId, ProjectId projectId, UUID buildId) {
        var decision = accessControl.authorize(
                new AuthorizationRequest(tenantId, actorId, projectId, Capability.PROJECT_VIEW, null, null));
        if (!decision.allowed()) return Optional.empty();

        return jdbcClient.sql("""
                        SELECT project.name AS project_name, project.timezone,
                               build.id AS build_id, build.name AS build_name, build.target_date,
                               calendar.id AS calendar_id, calendar.calendar_version, calendar.zone_id
                        FROM ringflow.project project
                        JOIN ringflow.build build ON build.project_id = project.id AND build.tenant_id = project.tenant_id
                        JOIN ringflow.business_calendar calendar ON calendar.id = build.calendar_id
                        WHERE project.tenant_id = :tenantId AND project.id = :projectId AND build.id = :buildId
                          AND project.state = 'ACTIVE' AND build.state = 'ACTIVE'
                        """)
                .param("tenantId", tenantId.value())
                .param("projectId", projectId.value())
                .param("buildId", buildId)
                .query((row, ignored) -> new ProjectContext(
                        tenantId,
                        projectId,
                        row.getString("project_name"),
                        row.getObject("build_id", UUID.class),
                        row.getString("build_name"),
                        row.getObject("target_date", java.time.LocalDate.class),
                        row.getObject("calendar_id", UUID.class),
                        new Version(row.getLong("calendar_version")),
                        ZoneId.of(row.getString("zone_id"))))
                .optional();
    }
}
