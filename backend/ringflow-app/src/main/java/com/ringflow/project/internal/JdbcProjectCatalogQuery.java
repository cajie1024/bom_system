package com.ringflow.project.internal;

import com.ringflow.identity.api.AccessControl;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ForbiddenOperationException;
import com.ringflow.project.api.ProjectCatalogQuery;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Profile;

@Component
@Profile("!static-smoke")
class JdbcProjectCatalogQuery implements ProjectCatalogQuery {

    private final JdbcClient jdbcClient;
    private final AccessControl accessControl;

    JdbcProjectCatalogQuery(JdbcClient jdbcClient, AccessControl accessControl) {
        this.jdbcClient = jdbcClient;
        this.accessControl = accessControl;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BuildSummary> listBuilds(TenantId tenantId, ActorId actorId, ProjectId projectId) {
        var decision = accessControl.authorize(
                new AuthorizationRequest(tenantId, actorId, projectId, Capability.PROJECT_VIEW, null, null));
        if (!decision.allowed()) {
            throw new ForbiddenOperationException(decision.reasonCode(), "Project access is not allowed");
        }
        return jdbcClient.sql("""
                        SELECT id, code, name, target_date
                        FROM ringflow.build
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND state = 'ACTIVE'
                        ORDER BY target_date, code, id
                        """)
                .param("tenantId", tenantId.value())
                .param("projectId", projectId.value())
                .query((row, ignored) -> new BuildSummary(
                        row.getObject("id", java.util.UUID.class),
                        row.getString("code"),
                        row.getString("name"),
                        row.getObject("target_date", java.time.LocalDate.class)))
                .list();
    }
}
