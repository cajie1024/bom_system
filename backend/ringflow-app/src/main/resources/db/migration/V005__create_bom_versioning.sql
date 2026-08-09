CREATE TABLE ringflow.bom_version (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid NOT NULL REFERENCES ringflow.project(id),
    build_id uuid NOT NULL REFERENCES ringflow.build(id),
    version_number integer NOT NULL,
    state varchar(24) NOT NULL DEFAULT 'DRAFT',
    based_on_version_id uuid REFERENCES ringflow.bom_version(id),
    row_version bigint NOT NULL DEFAULT 1,
    created_by uuid NOT NULL REFERENCES ringflow.identity_user(id),
    created_at timestamptz NOT NULL,
    published_at timestamptz,
    CONSTRAINT uq_bom_version_number UNIQUE (tenant_id, build_id, version_number),
    CONSTRAINT ck_bom_version_state CHECK (state IN ('DRAFT', 'PUBLISHED', 'SUPERSEDED')),
    CONSTRAINT ck_bom_version_row_version CHECK (row_version > 0)
);

CREATE UNIQUE INDEX uq_current_published_bom
    ON ringflow.bom_version (tenant_id, build_id)
    WHERE state = 'PUBLISHED';

CREATE TABLE ringflow.bom_occurrence (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    project_id uuid NOT NULL REFERENCES ringflow.project(id),
    build_id uuid NOT NULL REFERENCES ringflow.build(id),
    bom_version_id uuid NOT NULL REFERENCES ringflow.bom_version(id),
    parent_id uuid REFERENCES ringflow.bom_occurrence(id),
    occurrence_path varchar(4000) NOT NULL,
    depth integer NOT NULL,
    part_ref varchar(160) NOT NULL,
    display_name varchar(240) NOT NULL,
    quantity numeric(24, 8) NOT NULL,
    unit varchar(32) NOT NULL,
    readiness varchar(24) NOT NULL DEFAULT 'INCOMPLETE',
    lifecycle varchar(24) NOT NULL DEFAULT 'ACTIVE',
    row_version bigint NOT NULL DEFAULT 1,
    created_by uuid NOT NULL REFERENCES ringflow.identity_user(id),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_bom_occurrence_path UNIQUE (bom_version_id, occurrence_path),
    CONSTRAINT ck_bom_occurrence_depth CHECK (depth >= 0),
    CONSTRAINT ck_bom_occurrence_quantity CHECK (quantity > 0),
    CONSTRAINT ck_bom_occurrence_readiness CHECK (readiness IN ('INCOMPLETE', 'READY', 'STALE', 'CONFLICTED')),
    CONSTRAINT ck_bom_occurrence_lifecycle CHECK (lifecycle IN ('ACTIVE', 'REMOVED')),
    CONSTRAINT ck_bom_occurrence_row_version CHECK (row_version > 0)
);

CREATE INDEX ix_bom_occurrence_parent
    ON ringflow.bom_occurrence (tenant_id, bom_version_id, parent_id, id)
    WHERE lifecycle = 'ACTIVE';
CREATE INDEX ix_bom_occurrence_part
    ON ringflow.bom_occurrence (tenant_id, bom_version_id, part_ref)
    WHERE lifecycle = 'ACTIVE';

CREATE OR REPLACE FUNCTION ringflow.reject_published_bom_occurrence_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    version_state varchar(24);
BEGIN
    SELECT state INTO version_state
    FROM ringflow.bom_version
    WHERE id = OLD.bom_version_id;
    IF version_state IN ('PUBLISHED', 'SUPERSEDED') THEN
        RAISE EXCEPTION 'Published BOM occurrence is immutable' USING ERRCODE = '55000';
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END;
$$;

CREATE TRIGGER trg_bom_occurrence_immutable
BEFORE UPDATE OR DELETE ON ringflow.bom_occurrence
FOR EACH ROW EXECUTE FUNCTION ringflow.reject_published_bom_occurrence_mutation();

COMMENT ON COLUMN ringflow.bom_occurrence.part_ref IS 'A part may occur multiple times; this is never the occurrence identity';
