CREATE TABLE ringflow.identity_user (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    feishu_user_id varchar(160),
    display_name varchar(160) NOT NULL,
    avatar_url varchar(600),
    state varchar(24) NOT NULL DEFAULT 'ACTIVE',
    platform_admin boolean NOT NULL DEFAULT false,
    permission_version bigint NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_identity_feishu UNIQUE (tenant_id, feishu_user_id),
    CONSTRAINT ck_identity_state CHECK (state IN ('ACTIVE', 'SUSPENDED', 'DEPARTED')),
    CONSTRAINT ck_identity_permission_version CHECK (permission_version > 0)
);

CREATE TABLE ringflow.project_membership (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid NOT NULL,
    project_name varchar(160) NOT NULL,
    user_id uuid NOT NULL REFERENCES ringflow.identity_user(id),
    role varchar(32) NOT NULL,
    grade varchar(24) NOT NULL,
    professional_scope varchar(80),
    state varchar(24) NOT NULL DEFAULT 'ACTIVE',
    row_version bigint NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_project_membership UNIQUE (tenant_id, project_id, user_id),
    CONSTRAINT ck_membership_role CHECK (role IN ('PM', 'RD', 'PROCUREMENT', 'ADMIN')),
    CONSTRAINT ck_membership_grade CHECK (grade IN ('STAFF', 'LEADER')),
    CONSTRAINT ck_membership_state CHECK (state IN ('ACTIVE', 'SUSPENDED', 'REVOKED')),
    CONSTRAINT ck_membership_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_project_membership_user
    ON ringflow.project_membership (tenant_id, user_id, state);

CREATE TABLE ringflow.permission_grant (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid NOT NULL,
    user_id uuid NOT NULL REFERENCES ringflow.identity_user(id),
    capability varchar(80) NOT NULL,
    object_type varchar(80),
    object_id varchar(160),
    valid_from timestamptz NOT NULL,
    valid_until timestamptz,
    revoked_at timestamptz,
    granted_by uuid NOT NULL REFERENCES ringflow.identity_user(id),
    row_version bigint NOT NULL DEFAULT 1,
    CONSTRAINT ck_grant_window CHECK (valid_until IS NULL OR valid_until > valid_from),
    CONSTRAINT ck_grant_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_permission_grant_lookup
    ON ringflow.permission_grant (tenant_id, project_id, user_id, capability)
    WHERE revoked_at IS NULL;

CREATE TABLE ringflow.user_session (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    user_id uuid NOT NULL REFERENCES ringflow.identity_user(id),
    token_hash char(64) NOT NULL UNIQUE,
    session_version bigint NOT NULL,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    last_seen_at timestamptz NOT NULL,
    revoked_at timestamptz,
    CONSTRAINT ck_session_version CHECK (session_version > 0),
    CONSTRAINT ck_session_expiry CHECK (expires_at > created_at)
);

CREATE INDEX ix_user_session_active
    ON ringflow.user_session (tenant_id, user_id, expires_at)
    WHERE revoked_at IS NULL;

COMMENT ON TABLE ringflow.permission_grant IS 'Explicit, expiring object/action grants; absence never broadens role capability';
COMMENT ON COLUMN ringflow.user_session.token_hash IS 'SHA-256 of opaque browser token; raw token is never persisted';
