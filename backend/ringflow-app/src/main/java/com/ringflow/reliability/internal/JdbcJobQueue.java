package com.ringflow.reliability.internal;

import com.ringflow.reliability.api.JobQueue;
import com.ringflow.reliability.api.JobRequest;
import com.ringflow.reliability.api.LeasedJob;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.JdbcTime;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcJobQueue implements JobQueue {

    private final JdbcClient jdbcClient;
    private final Clock clock;
    private final JobBackoffPolicy backoffPolicy = new JobBackoffPolicy(Duration.ofSeconds(5), Duration.ofMinutes(15));

    JdbcJobQueue(JdbcClient jdbcClient, Clock clock) {
        this.jdbcClient = jdbcClient;
        this.clock = clock;
    }

    @Override
    @Transactional
    public UUID enqueue(JobRequest request) {
        var id = UUID.randomUUID();
        return jdbcClient.sql("""
                        INSERT INTO ringflow.background_job (
                            id, tenant_id, project_id, job_key, job_type, payload, max_attempts,
                            available_at, correlation_id, created_at
                        ) VALUES (
                            :id, :tenantId, :projectId, :jobKey, :jobType, CAST(:payload AS jsonb), :maxAttempts,
                            :availableAt, :correlationId, :createdAt
                        )
                        ON CONFLICT (tenant_id, job_key) DO UPDATE SET job_key = EXCLUDED.job_key
                        RETURNING id
                        """)
                .param("id", id)
                .param("tenantId", request.tenantId().value())
                .param("projectId", request.projectId() == null ? null : request.projectId().value())
                .param("jobKey", request.jobKey())
                .param("jobType", request.jobType())
                .param("payload", request.payloadJson())
                .param("maxAttempts", request.maxAttempts())
                .param("availableAt", JdbcTime.utc(request.availableAt()))
                .param("correlationId", request.correlationId().value())
                .param("createdAt", JdbcTime.utc(clock.instant()))
                .query(UUID.class)
                .single();
    }

    @Override
    @Transactional
    public Optional<LeasedJob> claim(String workerId, Duration leaseDuration, Instant now) {
        if (workerId.isBlank() || leaseDuration.isNegative() || leaseDuration.isZero()) {
            throw new IllegalArgumentException("Worker and lease duration are required");
        }
        return jdbcClient.sql("""
                        WITH candidate AS (
                            SELECT id
                            FROM ringflow.background_job
                            WHERE available_at <= :now
                              AND attempts < max_attempts
                              AND (
                                status IN ('PENDING', 'FAILED')
                                OR (status = 'RUNNING' AND locked_until < :now)
                              )
                            ORDER BY available_at, created_at
                            FOR UPDATE SKIP LOCKED
                            LIMIT 1
                        )
                        UPDATE ringflow.background_job job
                        SET status = 'RUNNING',
                            attempts = attempts + 1,
                            locked_by = :workerId,
                            locked_until = :lockedUntil,
                            started_at = COALESCE(started_at, :now),
                            row_version = row_version + 1
                        FROM candidate
                        WHERE job.id = candidate.id
                        RETURNING job.id, job.tenant_id, job.project_id, job.job_key, job.job_type,
                                  job.payload::text, job.attempts, job.max_attempts, job.correlation_id,
                                  job.locked_by, job.locked_until
                        """)
                .param("now", JdbcTime.utc(now))
                .param("workerId", workerId)
                .param("lockedUntil", JdbcTime.utc(now.plus(leaseDuration)))
                .query((row, ignored) -> new LeasedJob(
                        row.getObject("id", UUID.class),
                        new TenantId(row.getObject("tenant_id", UUID.class)),
                        nullableProjectId(row.getObject("project_id", UUID.class)),
                        row.getString("job_key"),
                        row.getString("job_type"),
                        row.getString("payload"),
                        row.getInt("attempts"),
                        row.getInt("max_attempts"),
                        new CorrelationId(row.getObject("correlation_id", UUID.class)),
                        row.getString("locked_by"),
                        row.getObject("locked_until", java.time.OffsetDateTime.class).toInstant()))
                .optional();
    }

    @Override
    @Transactional
    public void complete(UUID jobId, String workerId, Instant completedAt) {
        int updated = jdbcClient.sql("""
                        UPDATE ringflow.background_job
                        SET status = 'SUCCEEDED', completed_at = :completedAt,
                            locked_by = NULL, locked_until = NULL, row_version = row_version + 1
                        WHERE id = :id AND status = 'RUNNING' AND locked_by = :workerId
                        """)
                .param("id", jobId)
                .param("workerId", workerId)
                .param("completedAt", JdbcTime.utc(completedAt))
                .update();
        requireLease(updated);
    }

    @Override
    @Transactional
    public void fail(UUID jobId, String workerId, String errorCode, Instant failedAt) {
        var current = jdbcClient.sql("""
                        SELECT attempts, max_attempts
                        FROM ringflow.background_job
                        WHERE id = :id AND status = 'RUNNING' AND locked_by = :workerId
                        FOR UPDATE
                        """)
                .param("id", jobId)
                .param("workerId", workerId)
                .query((row, ignored) -> new Attempt(row.getInt("attempts"), row.getInt("max_attempts")))
                .optional()
                .orElseThrow(() -> new IllegalStateException("Job lease is no longer owned by this worker"));

        boolean dead = current.attempts() >= current.maxAttempts();
        jdbcClient.sql("""
                        UPDATE ringflow.background_job
                        SET status = :status, last_error_code = :errorCode,
                            available_at = :availableAt, locked_by = NULL, locked_until = NULL,
                            completed_at = :completedAt, row_version = row_version + 1
                        WHERE id = :id
                        """)
                .param("status", dead ? "DEAD" : "FAILED")
                .param("errorCode", errorCode)
                .param("availableAt", JdbcTime.utc(failedAt.plus(backoffPolicy.delayAfterAttempt(current.attempts()))))
                .param("completedAt", JdbcTime.utc(dead ? failedAt : null))
                .param("id", jobId)
                .update();
    }

    @Override
    @Transactional
    public void cancel(UUID jobId, Instant cancelledAt) {
        int updated = jdbcClient.sql("""
                        UPDATE ringflow.background_job
                        SET status = 'CANCELLED', completed_at = :cancelledAt,
                            locked_by = NULL, locked_until = NULL, row_version = row_version + 1
                        WHERE id = :id AND status IN ('PENDING', 'FAILED')
                        """)
                .param("id", jobId)
                .param("cancelledAt", JdbcTime.utc(cancelledAt))
                .update();
        if (updated != 1) {
            throw new IllegalStateException("Only pending or failed jobs can be cancelled");
        }
    }

    private static ProjectId nullableProjectId(UUID value) {
        return value == null ? null : new ProjectId(value);
    }

    private static void requireLease(int updated) {
        if (updated != 1) {
            throw new IllegalStateException("Job lease is no longer owned by this worker");
        }
    }

    private record Attempt(int attempts, int maxAttempts) {}
}
