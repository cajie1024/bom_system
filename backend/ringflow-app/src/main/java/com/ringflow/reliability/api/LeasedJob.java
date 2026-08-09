package com.ringflow.reliability.api;

import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Instant;
import java.util.UUID;

public record LeasedJob(
        UUID id,
        TenantId tenantId,
        ProjectId projectId,
        String jobKey,
        String jobType,
        String payloadJson,
        int attempt,
        int maxAttempts,
        CorrelationId correlationId,
        String workerId,
        Instant lockedUntil) {}
