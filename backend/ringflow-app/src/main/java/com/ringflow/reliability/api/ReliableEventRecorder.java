package com.ringflow.reliability.api;

import java.util.List;

public interface ReliableEventRecorder {

    void record(AuditEvent auditEvent, List<OutboxEvent> outboxEvents);
}
