CREATE TABLE ringflow.audit_event (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid,
    actor_id uuid,
    event_type varchar(120) NOT NULL,
    aggregate_type varchar(80) NOT NULL,
    aggregate_id varchar(160) NOT NULL,
    outcome varchar(24) NOT NULL,
    correlation_id uuid NOT NULL,
    payload jsonb NOT NULL,
    occurred_at timestamptz NOT NULL,
    CONSTRAINT ck_audit_outcome CHECK (outcome IN ('SUCCEEDED', 'DENIED', 'FAILED'))
);

CREATE INDEX ix_audit_event_tenant_time
    ON ringflow.audit_event (tenant_id, occurred_at DESC);
CREATE INDEX ix_audit_event_aggregate
    ON ringflow.audit_event (tenant_id, aggregate_type, aggregate_id, occurred_at DESC);

CREATE TABLE ringflow.outbox_event (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    event_type varchar(120) NOT NULL,
    aggregate_type varchar(80) NOT NULL,
    aggregate_id varchar(160) NOT NULL,
    correlation_id uuid NOT NULL,
    payload jsonb NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'PENDING',
    attempts integer NOT NULL DEFAULT 0,
    available_at timestamptz NOT NULL,
    locked_by varchar(120),
    locked_until timestamptz,
    created_at timestamptz NOT NULL,
    published_at timestamptz,
    row_version bigint NOT NULL DEFAULT 1,
    CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'PUBLISHING', 'PUBLISHED', 'DEAD')),
    CONSTRAINT ck_outbox_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_outbox_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_outbox_dispatch
    ON ringflow.outbox_event (status, available_at, created_at)
    WHERE status IN ('PENDING', 'PUBLISHING');

CREATE TABLE ringflow.background_job (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid,
    job_key varchar(200) NOT NULL,
    job_type varchar(120) NOT NULL,
    payload jsonb NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'PENDING',
    attempts integer NOT NULL DEFAULT 0,
    max_attempts integer NOT NULL,
    available_at timestamptz NOT NULL,
    locked_by varchar(120),
    locked_until timestamptz,
    correlation_id uuid NOT NULL,
    last_error_code varchar(120),
    created_at timestamptz NOT NULL,
    started_at timestamptz,
    completed_at timestamptz,
    row_version bigint NOT NULL DEFAULT 1,
    CONSTRAINT uq_background_job_key UNIQUE (tenant_id, job_key),
    CONSTRAINT ck_background_job_status CHECK (status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'DEAD', 'CANCELLED')),
    CONSTRAINT ck_background_job_attempts CHECK (attempts >= 0 AND max_attempts > 0),
    CONSTRAINT ck_background_job_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_background_job_claim
    ON ringflow.background_job (status, available_at, created_at)
    WHERE status IN ('PENDING', 'FAILED', 'RUNNING');

COMMENT ON TABLE ringflow.audit_event IS 'Append-only actor and system audit trail';
COMMENT ON TABLE ringflow.outbox_event IS 'Transactional domain events awaiting dispatch';
COMMENT ON TABLE ringflow.background_job IS 'Lease-based recoverable asynchronous work';
