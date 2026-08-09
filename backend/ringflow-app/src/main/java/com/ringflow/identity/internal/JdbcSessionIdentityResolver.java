package com.ringflow.identity.internal;

import com.ringflow.identity.api.RingFlowPrincipal;
import com.ringflow.identity.api.SessionIdentityResolver;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.JdbcTime;
import com.ringflow.sharedkernel.TenantId;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcSessionIdentityResolver implements SessionIdentityResolver {

    private final JdbcClient jdbcClient;
    private final Clock clock;
    private final SessionTokenHasher tokenHasher = new SessionTokenHasher();

    JdbcSessionIdentityResolver(JdbcClient jdbcClient, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RingFlowPrincipal> resolve(String opaqueToken) {
        if (opaqueToken == null || opaqueToken.isBlank()) return Optional.empty();
        return jdbcClient.sql("""
                        SELECT identity.tenant_id, identity.id, identity.permission_version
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
                .query((row, ignored) -> new RingFlowPrincipal(
                        new TenantId(row.getObject("tenant_id", java.util.UUID.class)),
                        new ActorId(row.getObject("id", java.util.UUID.class)),
                        row.getLong("permission_version")))
                .optional();
    }
}
