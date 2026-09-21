-- ============================================================================
-- V20260521_01: Add grading + late tracking to assignment_submissions.
--
-- WHY:
--   Teacher app/web flow can chot bai cua hoc sinh: "Da cham + diem", "Tre",
--   "Cham boi ai, luc nao". Truoc khi co cot, FE phai mock hoac luon hien 0,
--   khong the build flow grading that.
--
-- WHY tach `is_late` BOOLEAN thay vi derive tu (submittedAt > assignedAt.dueAt)?
--   Derive-on-read can JOIN assignment moi tinh duoc -> N+1 khi list submissions.
--   Persist BOOLEAN khi insert submission: 1 lan tinh, doc rat re. Tradeoff: phai
--   recompute neu teacher doi `dueAt` cua assignment sau khi student da nop —
--   xu ly o tang service (update late flag khi assignment.dueAt change).
--
-- WHY graded_by INT REFERENCES users(id)?
--   Multi-teacher class: can biet ai cham (audit). FK ON DELETE SET NULL khi
--   user deleted de khong mat record submission. Nullable vi submission moi
--   nop chua cham.
--
-- WHY KHONG add column `status` VARCHAR?
--   Status la DERIVED tu (grade IS NULL):
--     - grade != NULL  -> graded
--     - grade IS NULL  -> pending
--   Them column la duplicate state -> dong bo manual va de drift.
--
-- WHY dung `ADD COLUMN IF NOT EXISTS` (PostgreSQL 9.6+) thay vi DO block?
--   PostgreSQL ho tro native idempotency -> ngan hon T-SQL `IF COL_LENGTH IS NULL`
--   ma cac migration cu phai dung. Ngan, doc duoc, atomic.
-- ============================================================================

ALTER TABLE assignment_submissions
    ADD COLUMN IF NOT EXISTS grade VARCHAR(8);

ALTER TABLE assignment_submissions
    ADD COLUMN IF NOT EXISTS is_late BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE assignment_submissions
    ADD COLUMN IF NOT EXISTS graded_at TIMESTAMP;

ALTER TABLE assignment_submissions
    ADD COLUMN IF NOT EXISTS graded_by INTEGER;

-- FK graded_by -> users(id), ON DELETE SET NULL.
-- WHY ON DELETE SET NULL: xoa account user khong duoc xoa lich su cham bai.
-- WHY DO block: PostgreSQL khong ho tro `ADD CONSTRAINT IF NOT EXISTS` cho FK.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fk_assignment_submissions_graded_by_users'
    ) THEN
        ALTER TABLE assignment_submissions
            ADD CONSTRAINT fk_assignment_submissions_graded_by_users
            FOREIGN KEY (graded_by) REFERENCES users(id)
            ON DELETE SET NULL;
    END IF;
END$$;

-- Backfill `is_late` cho data cu: so sanh submitted_at vs assignment.due_at.
-- WHY chay UPDATE 1 lan luc migration: tat ca record cu duoc set flag dung
-- ngay; sau day chi can insert/update ke tu submission moi.
-- WHY syntax `UPDATE ... FROM ...`: PostgreSQL ho tro update voi join qua FROM
-- clause (khac voi T-SQL `UPDATE t SET ... FROM t JOIN ...`).
UPDATE assignment_submissions s
SET is_late = TRUE
FROM assignments a
WHERE a.id = s.assignment_id
  AND a.due_at IS NOT NULL
  AND s.submitted_at IS NOT NULL
  AND s.submitted_at > a.due_at;

-- Partial index ho tro filter "to grade" (grade IS NULL) — tab default trong UI.
-- WHY partial index: chi can rows chua cham; rows graded khong ton storage cho index.
CREATE INDEX IF NOT EXISTS ix_assignment_submissions_pending
    ON assignment_submissions(assignment_id)
    WHERE grade IS NULL;
