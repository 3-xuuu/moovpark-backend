-- ============================================================================
-- V20260523_01: Thêm session_date vào reports.
--
-- WHY tách session_date khoi created_at:
--   Truoc day report chi co created_at = thoi diem teacher bam "Generate".
--   User case: teacher tao report ngay 23/5 cho BUOI HOC ngay 28/5 → UI hien
--   ngay 23 → parent/admin tuong report sai → tim kiem theo ngay buoi hoc fail.
--   Tach 2 truong: created_at giu nguyen audit timestamp (immutable, system-set),
--   session_date la business field (mutable, user-set, ngay cua buoi hoc).
--
-- WHY DATE (khong TIMESTAMP):
--   Buoi hoc anchor o NGAY, khong phai gio cu the. Tranh issue timezone khi
--   parent o tz khac teacher → hien thi lech ngay. Pure DATE = stable cross-tz.
--
-- WHY NULL allowed:
--   Legacy reports (truoc 23/5/2026) khong co thong tin session_date. Backfill
--   bang created_at se sai semantic (nhung report tao bu cho buoi cu se bi
--   gan ngay tao thay vi ngay buoi). De NULL → UI fallback hien created_at,
--   admin co the edit sau neu can.
-- ============================================================================

ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS session_date DATE NULL;

-- WHY index: query report theo session_date la use-case hien huu (parent filter
-- report cua con theo ngay buoi, admin export report theo tuan/thang). Khong
-- index → seq scan toan bang khi reports lon.
CREATE INDEX IF NOT EXISTS ix_reports_session_date
    ON reports(session_date);
