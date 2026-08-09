package com.ringflow.identity.internal;

import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import com.ringflow.identity.api.UnauthenticatedException;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.JdbcTime;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcSessionQuery implements SessionQuery {

    private final JdbcClient jdbcClient;
    private final Clock clock;
    private final SessionTokenHasher tokenHasher = new SessionTokenHasher();
    private final IdentityPolicy policy = new IdentityPolicy();

    JdbcSessionQuery(JdbcClient jdbcClient, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public SessionProjection findByOpaqueToken(String opaqueToken) {
        var user = jdbcClient.sql("""
                        SELECT identity.id, identity.tenant_id, identity.display_name, identity.avatar_url,
                               identity.permission_version, identity.platform_admin
                        FROM ringflow.user_session session
                        JOIN ringflow.identity_user identity ON identity.id = session.user_id
                        WHERE session.token_hash = :tokenHash
                          AND session.revoked_at IS NULL
                          AND session.expires_at > :now
                          AND session.session_version = identity.permission_version
                          AND identity.state = 'ACTIVE'
                        """)
                .param("tokenHash", tokenHasher.hash(opaqueToken))
                .param("now", JdbcTime.utc(clock.instant()))
                .query((row, ignored) -> new ActiveUser(
                        row.getObject("id", UUID.class),
                        row.getObject("tenant_id", UUID.class),
                        row.getString("display_name"),
                        row.getString("avatar_url"),
                        row.getLong("permission_version"),
                        row.getBoolean("platform_admin")))
                .optional()
                .orElseThrow(UnauthenticatedException::new);

        List<SessionProjection.ProjectMembershipSummary> memberships = jdbcClient.sql("""
                        SELECT membership.project_id, membership.role, membership.grade,
                               membership.professional_scope, membership.project_name
                        FROM ringflow.project_membership membership
                        WHERE membership.tenant_id = :tenantId
                          AND membership.user_id = :userId
                          AND membership.state = 'ACTIVE'
                        ORDER BY membership.project_name, membership.project_id
                        """)
                .param("tenantId", user.tenantId())
                .param("userId", user.id())
                .query((row, ignored) -> {
                    var membership = new Membership(
                            new TenantId(user.tenantId()),
                            new ProjectId(row.getObject("project_id", UUID.class)),
                            new ActorId(user.id()),
                            ProjectRole.valueOf(row.getString("role")),
                            ResponsibilityGrade.valueOf(row.getString("grade")),
                            row.getString("professional_scope"),
                            Membership.State.ACTIVE);
                    return new SessionProjection.ProjectMembershipSummary(
                            membership.projectId().value(),
                            row.getString("project_name"),
                            membership.role(),
                            membership.grade(),
                            policy.capabilitiesFor(membership));
                })
                .list();

        Set<Capability> platformCapabilities = user.platformAdmin()
                ? EnumSet.of(Capability.MEMBER_ADMIN)
                : EnumSet.noneOf(Capability.class);
        return new SessionProjection(
                new SessionProjection.UserSummary(user.id(), user.displayName(), user.avatarUrl()),
                user.permissionVersion(),
                memberships,
                platformCapabilities);
    }

    private record ActiveUser(
            UUID id,
            UUID tenantId,
            String displayName,
            String avatarUrl,
            long permissionVersion,
            boolean platformAdmin) {}
}
