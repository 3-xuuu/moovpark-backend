-- =============================================================================
-- MoovPark — Migration: Pool teachers & students at root tenant + zone assignments
-- Target DB: PostgreSQL
--
-- BUSINESS CONTEXT
-- ----------------
-- Refactor mo hinh "Complex/Center la root tenant — Zone/Partner la operational
-- leaf". Teacher va Student tu nay thuoc ROOT (Complex/Center), Zone REFERENCE
-- teacher qua teacher_zone_assignments va student qua StudentClass enrollment.
--
-- IDEMPOTENT: Migration nay co the chay lai an toan.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. teachers: drop partner_id, add root_tenant_id (NULL)
-- ---------------------------------------------------------------------------

-- 1a. Drop FK constraint cu (neu co) — tim theo information_schema.
DO $$
DECLARE
    fk_name TEXT;
BEGIN
    SELECT tc.constraint_name INTO fk_name
    FROM information_schema.table_constraints tc
    JOIN information_schema.key_column_usage kcu
      ON tc.constraint_name = kcu.constraint_name
     AND tc.table_name = kcu.table_name
    WHERE tc.table_name = 'teachers'
      AND tc.constraint_type = 'FOREIGN KEY'
      AND kcu.column_name = 'partner_id'
    LIMIT 1;
    IF fk_name IS NOT NULL THEN
        EXECUTE 'ALTER TABLE teachers DROP CONSTRAINT ' || quote_ident(fk_name);
    END IF;
END$$;

-- 1b. Drop index cu
DROP INDEX IF EXISTS ix_teachers_partner_id;

-- 1c. Drop column partner_id
ALTER TABLE teachers DROP COLUMN IF EXISTS partner_id;

-- 1d. Add root_tenant_id NULL
-- WHY NULL: Public apply flow — applicant chua biet Complex nao -> NULL = pending.
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS root_tenant_id INT NULL;

-- 1e. Index + FK
CREATE INDEX IF NOT EXISTS ix_teachers_root_tenant_id ON teachers(root_tenant_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_teachers_root_tenant'
          AND table_name = 'teachers'
    ) THEN
        ALTER TABLE teachers
            ADD CONSTRAINT fk_teachers_root_tenant
            FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
    END IF;
END$$;

-- ---------------------------------------------------------------------------
-- 2. students: drop partner_id, add root_tenant_id (NULL)
-- ---------------------------------------------------------------------------

DO $$
DECLARE
    fk_name TEXT;
BEGIN
    SELECT tc.constraint_name INTO fk_name
    FROM information_schema.table_constraints tc
    JOIN information_schema.key_column_usage kcu
      ON tc.constraint_name = kcu.constraint_name
     AND tc.table_name = kcu.table_name
    WHERE tc.table_name = 'students'
      AND tc.constraint_type = 'FOREIGN KEY'
      AND kcu.column_name = 'partner_id'
    LIMIT 1;
    IF fk_name IS NOT NULL THEN
        EXECUTE 'ALTER TABLE students DROP CONSTRAINT ' || quote_ident(fk_name);
    END IF;
END$$;

DROP INDEX IF EXISTS ix_students_partner_id;

ALTER TABLE students DROP COLUMN IF EXISTS partner_id;

-- WHY NULL:
--   -> Cho phase migration, tranh constraint violation tren row cu chua co data.
ALTER TABLE students ADD COLUMN IF NOT EXISTS root_tenant_id INT NULL;

CREATE INDEX IF NOT EXISTS ix_students_root_tenant_id ON students(root_tenant_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_students_root_tenant'
          AND table_name = 'students'
    ) THEN
        ALTER TABLE students
            ADD CONSTRAINT fk_students_root_tenant
            FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
    END IF;
END$$;

-- ---------------------------------------------------------------------------
-- 3. teacher_zone_assignments — junction Teacher <-> Zone
-- ---------------------------------------------------------------------------
-- WHY junction co metadata (status, assigned_at, assigned_by):
--   -> @ManyToMany thuan chi cho phep 2 FK. Can audit + soft-remove ->
--      promote thanh entity rieng.
CREATE TABLE IF NOT EXISTS teacher_zone_assignments (
    id           SERIAL PRIMARY KEY,
    teacher_id   INT NOT NULL,
    zone_id      INT NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    assigned_at  TIMESTAMP    NOT NULL DEFAULT (NOW() AT TIME ZONE 'UTC'),
    assigned_by  INT NULL,
    created_at   TIMESTAMP    NULL,
    updated_at   TIMESTAMP    NULL,
    CONSTRAINT fk_tza_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE,
    CONSTRAINT fk_tza_zone    FOREIGN KEY (zone_id)    REFERENCES partners(id),
    CONSTRAINT uq_tza_teacher_zone UNIQUE (teacher_id, zone_id)
);

CREATE INDEX IF NOT EXISTS ix_tza_zone    ON teacher_zone_assignments(zone_id);
CREATE INDEX IF NOT EXISTS ix_tza_teacher ON teacher_zone_assignments(teacher_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- DROP TABLE teacher_zone_assignments;
-- ALTER TABLE teachers  DROP CONSTRAINT fk_teachers_root_tenant;
-- ALTER TABLE teachers  DROP COLUMN root_tenant_id;
-- ALTER TABLE students  DROP CONSTRAINT fk_students_root_tenant;
-- ALTER TABLE students  DROP COLUMN root_tenant_id;
-- ALTER TABLE teachers  ADD COLUMN partner_id INT NULL;
-- ALTER TABLE students  ADD COLUMN partner_id INT NULL;
