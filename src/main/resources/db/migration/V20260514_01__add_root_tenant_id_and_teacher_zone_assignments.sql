-- =============================================================================
-- MoovPark — Migration: Pool teachers & students at root tenant + zone assignments
-- Target DB: SQL Server
--
-- BUSINESS CONTEXT
-- ----------------
-- Refactor mo hinh "Complex/Center la root tenant — Zone/Partner la operational
-- leaf". Teacher va Student tu nay thuoc ROOT (Complex/Center), Zone REFERENCE
-- teacher qua teacher_zone_assignments va student qua StudentClass enrollment.
--
-- IDEMPOTENT: Migration nay co the chay lai an toan (sau khi flyway repair).
-- Moi ALTER deu wrap bang IF [NOT] EXISTS de re-run khong throw.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. teachers: drop partner_id, add root_tenant_id (NULL)
-- ---------------------------------------------------------------------------

-- 1a. Drop FK constraint cu (neu co)
DECLARE @fkName NVARCHAR(128);
SELECT @fkName = name FROM sys.foreign_keys
 WHERE parent_object_id = OBJECT_ID('teachers')
   AND OBJECT_NAME(referenced_object_id) = 'partners'
   AND EXISTS (
       SELECT 1 FROM sys.foreign_key_columns fkc
        JOIN sys.columns c
          ON c.object_id = fkc.parent_object_id
         AND c.column_id = fkc.parent_column_id
        WHERE fkc.constraint_object_id = sys.foreign_keys.object_id
          AND c.name = 'partner_id'
   );
IF @fkName IS NOT NULL EXEC('ALTER TABLE teachers DROP CONSTRAINT ' + @fkName);
GO

-- 1b. Drop index cu
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_teachers_partner_id' AND object_id = OBJECT_ID('teachers'))
    DROP INDEX IX_teachers_partner_id ON teachers;
GO

-- 1c. Drop column partner_id
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('teachers') AND name = 'partner_id')
    ALTER TABLE teachers DROP COLUMN partner_id;
GO

-- 1d. Add root_tenant_id NULL
-- WHY NULL: Public apply flow — applicant chua biet Complex nao -> NULL = pending.
-- WHY IF NOT EXISTS: re-run sau fail mid-state.
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('teachers') AND name = 'root_tenant_id')
    ALTER TABLE teachers ADD root_tenant_id INT NULL;
GO

-- 1e. Index + FK
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_teachers_root_tenant_id' AND object_id = OBJECT_ID('teachers'))
    CREATE INDEX IX_teachers_root_tenant_id ON teachers(root_tenant_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_teachers_root_tenant')
    ALTER TABLE teachers
        ADD CONSTRAINT FK_teachers_root_tenant
        FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
GO

-- ---------------------------------------------------------------------------
-- 2. students: drop partner_id, add root_tenant_id (NULL)
-- ---------------------------------------------------------------------------

DECLARE @fkName2 NVARCHAR(128);
SELECT @fkName2 = name FROM sys.foreign_keys
 WHERE parent_object_id = OBJECT_ID('students')
   AND OBJECT_NAME(referenced_object_id) = 'partners'
   AND EXISTS (
       SELECT 1 FROM sys.foreign_key_columns fkc
        JOIN sys.columns c
          ON c.object_id = fkc.parent_object_id
         AND c.column_id = fkc.parent_column_id
        WHERE fkc.constraint_object_id = sys.foreign_keys.object_id
          AND c.name = 'partner_id'
   );
IF @fkName2 IS NOT NULL EXEC('ALTER TABLE students DROP CONSTRAINT ' + @fkName2);
GO

IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_students_partner_id' AND object_id = OBJECT_ID('students'))
    DROP INDEX IX_students_partner_id ON students;
GO

IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('students') AND name = 'partner_id')
    ALTER TABLE students DROP COLUMN partner_id;
GO

-- WHY NULL:
--   -> SQL Server cam ADD NOT NULL column khong default vao table khong empty.
--      De NULL cho phase migration. Sau khi backfill + service guard insert moi,
--      them ALTER COLUMN NOT NULL o migration sau (V20260515+).
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('students') AND name = 'root_tenant_id')
    ALTER TABLE students ADD root_tenant_id INT NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_students_root_tenant_id' AND object_id = OBJECT_ID('students'))
    CREATE INDEX IX_students_root_tenant_id ON students(root_tenant_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_students_root_tenant')
    ALTER TABLE students
        ADD CONSTRAINT FK_students_root_tenant
        FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
GO

-- ---------------------------------------------------------------------------
-- 3. teacher_zone_assignments — junction Teacher <-> Zone
-- ---------------------------------------------------------------------------
-- WHY junction co metadata (status, assigned_at, assigned_by):
--   -> @ManyToMany thuan chi cho phep 2 FK. Can audit + soft-remove ->
--      promote thanh entity rieng.
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'teacher_zone_assignments')
BEGIN
    CREATE TABLE teacher_zone_assignments (
        id           INT IDENTITY(1,1) PRIMARY KEY,
        teacher_id   INT NOT NULL,
        zone_id      INT NOT NULL,
        status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
        assigned_at  DATETIME2    NOT NULL DEFAULT SYSUTCDATETIME(),
        assigned_by  INT NULL,
        created_at   DATETIME2    NULL,
        updated_at   DATETIME2    NULL,
        CONSTRAINT FK_tza_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE,
        CONSTRAINT FK_tza_zone    FOREIGN KEY (zone_id)    REFERENCES partners(id),
        CONSTRAINT UQ_tza_teacher_zone UNIQUE (teacher_id, zone_id)
    );

    CREATE INDEX IX_tza_zone    ON teacher_zone_assignments(zone_id);
    CREATE INDEX IX_tza_teacher ON teacher_zone_assignments(teacher_id);
END;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- DROP TABLE teacher_zone_assignments;
-- ALTER TABLE teachers  DROP CONSTRAINT FK_teachers_root_tenant;
-- ALTER TABLE teachers  DROP COLUMN root_tenant_id;
-- ALTER TABLE students  DROP CONSTRAINT FK_students_root_tenant;
-- ALTER TABLE students  DROP COLUMN root_tenant_id;
-- ALTER TABLE teachers  ADD partner_id INT NULL;
-- ALTER TABLE students  ADD partner_id INT NULL;
