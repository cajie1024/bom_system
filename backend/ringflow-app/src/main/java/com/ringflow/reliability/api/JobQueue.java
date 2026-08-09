package com.ringflow.reliability.api;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface JobQueue {

    UUID enqueue(JobRequest request);

    Optional<LeasedJob> claim(String workerId, Duration leaseDuration, Instant now);

    void complete(UUID jobId, String workerId, Instant completedAt);

    void fail(UUID jobId, String workerId, String errorCode, Instant failedAt);

    void cancel(UUID jobId, Instant cancelledAt);
}
