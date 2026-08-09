CREATE TABLE ringflow.project (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    name varchar(160) NOT NULL,
    code varchar(64) NOT NULL,
    timezone varchar(80) NOT NULL,
    state varchar(24) NOT NULL DEFAULT 'ACTIVE',
    row_version bigint NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_project_code UNIQUE (tenant_id, code),
    CONSTRAINT ck_project_state CHECK (state IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT ck_project_row_version CHECK (row_version > 0)
);

CREATE TABLE ringflow.business_calendar (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    name varchar(160) NOT NULL,
    zone_id varchar(80) NOT NULL,
    calendar_version bigint NOT NULL DEFAULT 1,
    row_version bigint NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_business_calendar_name UNIQUE (tenant_id, name),
    CONSTRAINT ck_calendar_version CHECK (calendar_version > 0 AND row_version > 0)
);

CREATE TABLE ringflow.business_calendar_day (
    calendar_id uuid NOT NULL REFERENCES ringflow.business_calendar(id),
    business_date date NOT NULL,
    day_type varchar(32) NOT NULL,
    label varchar(160),
    PRIMARY KEY (calendar_id, business_date),
    CONSTRAINT ck_calendar_day_type CHECK (day_type IN ('HOLIDAY', 'MAKEUP_WORKDAY'))
);

CREATE TABLE ringflow.build (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid NOT NULL REFERENCES ringflow.project(id),
    calendar_id uuid NOT NULL REFERENCES ringflow.business_calendar(id),
    code varchar(64) NOT NULL,
    name varchar(160) NOT NULL,
    target_date date NOT NULL,
    state varchar(24) NOT NULL DEFAULT 'ACTIVE',
    row_version bigint NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_build_code UNIQUE (tenant_id, project_id, code),
    CONSTRAINT ck_build_state CHECK (state IN ('ACTIVE', 'CLOSED', 'ARCHIVED')),
    CONSTRAINT ck_build_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_build_project ON ringflow.build (tenant_id, project_id, state);

ALTER TABLE ringflow.project_membership
    ADD CONSTRAINT fk_membership_project FOREIGN KEY (project_id) REFERENCES ringflow.project(id);

COMMENT ON TABLE ringflow.business_calendar_day IS 'Only exceptions to the weekend weekday rule are stored';
