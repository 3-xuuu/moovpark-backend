-- ============================================================================
-- V20260521_01: Add grading + late tracking to assignment_submissions.
--
-- WHY:
--   Teacher app/web flow can chot bai cua hoc sinh: "Da cham + diem", "Tre",
--   "Cham boi ai, luc nao". Truoc khi co cot, FE phai mock hoac luon hien 0,
--   khong the build flow grading that.
--
-- WHY tach `is_late` BIT thay vi derive tu (submittedAt > assignedAt.dueAt)?
--   Derive-on-read can JOIN assignment moi tinh duoc -> N+1 khi list submissions.
--   Persist BIT khi insert submission: 1 lan tinh, doc rat re. Tradeoff: phai
--   recompute neu teacher doi `dueAt` cua assignment sau khi student da nop —
--   xu ly o tang service (update late flag khi assignment.dueAt change).
--
-- WHY graded_by INT REFERENCES users(id)?
--   Multi-teacher class: can biet ai cham (audit). FK SET NULL khi user deleted
--   de khong mat record submission. Nullable vi submission moi nop chua cham.
--
-- WHY KHONG add column `status` VARCHAR?
--   Status la DERIVED tu (grade IS NULL) + (is_late):
--     - grade != NULL  -> graded
--     - grade IS NULL  -> pending
--   Them column la duplicate state -> dong bo manual va de drift.
-- ============================================================================

IF COL_LENGTH('dbo.assignment_submissions', 'grade') IS NULL
BEGIN
    ALTER TABLE dbo.assignment_submissions
        ADD grade NVARCHAR(8) NULL;
END
GO

IF COL_LENGTH('dbo.assignment_submissions', 'is_late') IS NULL
BEGIN
    ALTER TABLE dbo.assignment_submissions
        ADD is_late BIT NOT NULL
            CONSTRAINT DF_assignment_submissions_is_late DEFAULT 0;
END
GO

IF COL_LENGTH('dbo.assignment_submissions', 'graded_at') IS NULL
BEGIN
    ALTER TABLE dbo.assignment_submissions
        ADD graded_at DATETIME2 NULL;
END
GO

IF COL_LENGTH('dbo.assignment_submissions', 'graded_by') IS NULL
BEGIN
    ALTER TABLE dbo.assignment_submissions
        ADD graded_by INT NULL;
END
GO

-- FK graded_by -> users(id), ON DELETE SET NULL.
-- WHY ON DELETE SET NULL: xoa account user khong duoc xoa lich su cham bai.
IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys
    WHERE name = 'FK_assignment_submissions_graded_by_users'
)
BEGIN
    ALTER TABLE dbo.assignment_submissions
        ADD CONSTRAINT FK_assignment_submissions_graded_by_users
            FOREIGN KEY (graded_by) REFERENCES dbo.users(id)
            ON DELETE SET NULL;
END
GO

-- Backfill `is_late` cho data cu: so sanh submitted_at vs assignment.due_at.
-- WHY chay UPDATE 1 lan luc migration: tat ca record cu duoc set flag dung
-- ngay; sau day chi cần insert/update ke tu submission moi.
UPDATE s
SET s.is_late = 1
FROM dbo.assignment_submissions s
JOIN dbo.assignments a ON a.id = s.assignment_id
WHERE a.due_at IS NOT NULL
  AND s.submitted_at IS NOT NULL
  AND s.submitted_at > a.due_at;
GO

-- Index ho tro filter "to grade" (grade IS NULL) — la tab default trong UI.
-- WHY filtered index: chi can rows chua cham; rows graded khong ton storage cho index.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_assignment_submissions_pending'
      AND object_id = OBJECT_ID('dbo.assignment_submissions')
)
BEGIN
    CREATE INDEX IX_assignment_submissions_pending
        ON dbo.assignment_submissions(assignment_id)
        WHERE grade IS NULL;
END
GO
