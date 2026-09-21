-- ──────────────────────────────────────────────────────────────────────────
-- Attendance reporting foundation (Phase 1)
--
-- WHY: bang `attendances` chi luu (class_schedule_id, student_id, status).
-- Moi bao cao theo ngay buoc JOIN `class_schedules` -> khong index duoc, va
-- `created_at` la thoi diem giao vien bam nut, KHONG phai ngay buoi hoc.
-- Denormalize `session_date` de moi query thong ke loc duoc theo ngay + index.
--
-- WHY `source`: bang nay co 3 writer — teacher app (Flutter), teacher-web, va
-- MoovPassServiceImpl (quet cong tu ghi PRESENT). Khong tach nguon thi bao cao
-- "ti le giao vien tuan thu diem danh" se dem ca ban ghi may quet tao ra.
--
-- WHY `recorded_by_teacher_id` nullable: ban ghi do MoovPass scan tao khong
-- gan voi giao vien nao.
-- ──────────────────────────────────────────────────────────────────────────

-- ── 1. Cot moi (additive, nullable het -> khong pha client dang chay) ──
ALTER TABLE attendances ADD COLUMN IF NOT EXISTS session_date DATE;
ALTER TABLE attendances ADD COLUMN IF NOT EXISTS recorded_at TIMESTAMP;
ALTER TABLE attendances ADD COLUMN IF NOT EXISTS recorded_by_teacher_id INTEGER;
ALTER TABLE attendances ADD COLUMN IF NOT EXISTS source VARCHAR(32);

-- ── 2. Backfill session_date tu class_schedules.date ──
UPDATE attendances a
SET session_date = cs.date
FROM class_schedules cs
WHERE a.class_schedule_id = cs.id
  AND a.session_date IS NULL;

-- ── 3. Backfill source tu `note` ──
-- MoovPassServiceImpl ghi note co prefix "Automatically checked in via MoovPass
-- scan by staff ID x" hoac "Automatically updated to PRESENT via MoovPass scan
-- by staff ID x". Moi ban ghi khac coi la do giao vien diem danh.
UPDATE attendances
SET source = CASE
    WHEN note LIKE 'Automatically%via MoovPass%' THEN 'MOOVPASS_SCAN'
    ELSE 'TEACHER'
END
WHERE source IS NULL;

-- ── 4. Backfill recorded_at = created_at ──
-- Xap xi tot nhat cho data cu: khong con nguon nao khac de biet thoi diem ghi.
UPDATE attendances SET recorded_at = created_at WHERE recorded_at IS NULL;

-- ── 5. Convert `status` tu ORDINAL (int) sang STRING ──
--
-- WHY: @Enumerated(ORDINAL) khien viec chen mot gia tri enum vao GIUA day se
-- lam sai lech toan bo data cu, va query SQL tay phai tu map so -> ten.
--
-- Mapping 0..4 khop dung thu tu khai bao trong AttendanceStatus.java:
--   0=PRESENT 1=ABSENT 2=LEAVE_REQUESTED 3=LEAVE_APPROVED 4=LATE
--
-- WHY boc trong DO $$ + kiem tra data_type: buoc nay dung DROP/RENAME nen KHONG
-- idempotent. Neu Flyway fail giua chung roi retry, guard nay lam no thanh no-op
-- thay vi vo. Cung an toan khi DB moi tao da co san cot dang text.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'attendances'
          AND column_name = 'status'
          AND data_type IN ('integer', 'smallint', 'bigint')
    ) THEN
        ALTER TABLE attendances ADD COLUMN status_txt VARCHAR(32);

        UPDATE attendances SET status_txt = CASE status
            WHEN 0 THEN 'PRESENT'
            WHEN 1 THEN 'ABSENT'
            WHEN 2 THEN 'LEAVE_REQUESTED'
            WHEN 3 THEN 'LEAVE_APPROVED'
            WHEN 4 THEN 'LATE'
            ELSE 'PRESENT'
        END;

        ALTER TABLE attendances DROP COLUMN status;
        ALTER TABLE attendances RENAME COLUMN status_txt TO status;
    END IF;
END $$;

-- ── 6. Index cho query thong ke ──
-- (partner_id, session_date): bao cao tong quan / theo lop cua 1 trung tam.
-- (student_id, session_date): lich su diem danh 1 hoc sinh (family-web Phase 4).
-- (teacher_id, schedule_id) tren check_ins: bo `existsByScheduleId` goi tung
--   schedule mot trong getTeacherMonthlyStats.
CREATE INDEX IF NOT EXISTS ix_attendances_partner_session ON attendances (partner_id, session_date);
CREATE INDEX IF NOT EXISTS ix_attendances_student_session ON attendances (student_id, session_date);
CREATE INDEX IF NOT EXISTS ix_check_ins_teacher_schedule  ON check_ins (teacher_id, schedule_id);
