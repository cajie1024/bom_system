package com.ringflow.reliability.api;

import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.Instant;
import java.util.Objects;

public record JobRequest(
        TenantId tenantId,
        ProjectId projectId,
        String jobKey,
        String jobType,
        String payloadJson,
        int maxAttempts,
        Instant availableAt,
        CorrelationId correlationId) {

    public JobRequest {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(jobKey, "jobKey");
        Objects.requireNonNull(jobType, "jobType");
        Objects.requireNonNull(payloadJson, "payloadJson");
        Objects.requireNonNull(availableAt, "availableAt");
        Objects.requireNonNull(correlationId, "correlationId");
        if (jobKey.isBlank() || jobType.isBlank()) {
            throw new IllegalArgumentException("Job key and type must not be blank");
        }
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be positive");
        }
    }
}
