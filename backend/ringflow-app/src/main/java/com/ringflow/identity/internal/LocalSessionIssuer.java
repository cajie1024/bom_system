package com.ringflow.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import com.ringflow.sharedkernel.JdbcTime;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile({"local", "integration"})
class LocalSessionIssuer {

    private static final UUID DEFAULT_USER_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID PM_USER_ID = UUID.fromString("99999999-9999-4999-8999-999999999999");
    private final JdbcClient jdbcClient;
    private final Clock clock;
    private final Environment environment;
    private final SessionTokenHasher tokenHasher = new SessionTokenHasher();

    LocalSessionIssuer(JdbcClient jdbcClient, Clock clock, Environment environment) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
        this.environment = environment;
    }

    @Transactional
    String issue(String persona) {
        var configuredUserId = UUID.fromString(
                environment.getProperty("ringflow.fixtures.user-id", DEFAULT_USER_ID.toString()));
        var userId = "pm".equalsIgnoreCase(persona) ? PM_USER_ID : configuredUserId;
        var user = jdbcClient.sql("""
                        SELECT tenant_id, permission_version
                        FROM ringflow.identity_user
                        WHERE id = :userId AND state = 'ACTIVE'
                        """)
                .param("userId", userId)
                .query((row, ignored) -> new FixtureUser(
                        row.getObject("tenant_id", UUID.class), row.getLong("permission_version")))
                .optional()
                .orElseThrow(() -> new IllegalStateException("Local fixture user is missing; verify profile Flyway locations"));
        var token = UUID.randomUUID() + "." + UUID.randomUUID();
        var now = clock.instant();
        jdbcClient.sql("""
                        INSERT INTO ringflow.user_session (
                            id, tenant_id, user_id, token_hash, session_version,
                            created_at, expires_at, last_seen_at
                        ) VALUES (
                            :id, :tenantId, :userId, :tokenHash, :sessionVersion,
                            :now, :expiresAt, :now
                        )
                        """)
                .param("id", UUID.randomUUID())
                .param("tenantId", user.tenantId())
                .param("userId", userId)
                .param("tokenHash", tokenHasher.hash(token))
                .param("sessionVersion", user.permissionVersion())
                .param("now", JdbcTime.utc(now))
                .param("expiresAt", JdbcTime.utc(now.plus(Duration.ofHours(8))))
                .update();
        return token;
    }

    private record FixtureUser(UUID tenantId, long permissionVersion) {}
}
