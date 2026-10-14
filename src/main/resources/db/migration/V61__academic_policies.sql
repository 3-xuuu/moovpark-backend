-- H3: versioned academic policy overrides shared by report cards and student lifecycle.
CREATE TABLE academic_policies (
    id                 SERIAL PRIMARY KEY,
    root_tenant_id     INTEGER     NOT NULL REFERENCES partners(id),
    scope              VARCHAR(12) NOT NULL,
    scope_id           INTEGER     NOT NULL,
    lineage_id         UUID        NOT NULL,
    version            INTEGER     NOT NULL,
    status             VARCHAR(12) NOT NULL DEFAULT 'DRAFT',
    pack_key           VARCHAR(64),
    policy             TEXT        NOT NULL,
    published_at       TIMESTAMP,
    published_by_user_id INTEGER,
    created_by_user_id INTEGER,
    created_at         TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP,
    CONSTRAINT ck_academic_policies_scope CHECK (scope IN ('ROOT', 'BRANCH', 'COURSE')),
    CONSTRAINT ck_academic_policies_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT uq_academic_policies_version UNIQUE (lineage_id, version)
);

CREATE INDEX idx_academic_policies_resolve
    ON academic_policies(root_tenant_id, scope, scope_id, status, version DESC);
