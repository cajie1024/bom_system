package com.ringflow.identity.internal;

import com.ringflow.identity.api.AccessControl;
import com.ringflow.identity.api.AuthorizationDecision;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@Profile("!static-smoke")
class JdbcAccessControl implements AccessControl {

    private final JdbcClient jdbcClient;
    private final IdentityPolicy policy = new IdentityPolicy();

    JdbcAccessControl(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public AuthorizationDecision authorize(AuthorizationRequest request) {
        if (request.projectId() == null) {
            return AuthorizationDecision.deny("PROJECT_MEMBERSHIP_REQUIRED");
        }
        Optional<Membership> membership = jdbcClient.sql("""
                        SELECT role, grade, professional_scope, state
                        FROM ringflow.project_membership
                        WHERE tenant_id = :tenantId AND project_id = :projectId AND user_id = :userId
                        """)
                .param("tenantId", request.tenantId().value())
                .param("projectId", request.projectId().value())
                .param("userId", request.actorId().value())
                .query((row, ignored) -> new Membership(
                        request.tenantId(),
                        request.projectId(),
                        request.actorId(),
                        ProjectRole.valueOf(row.getString("role")),
                        ResponsibilityGrade.valueOf(row.getString("grade")),
                        row.getString("professional_scope"),
                        Membership.State.valueOf(row.getString("state"))))
                .optional();
        return policy.decide(request, membership.orElse(null));
    }
}
