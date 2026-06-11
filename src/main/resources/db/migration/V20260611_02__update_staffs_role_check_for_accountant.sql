-- ============================================================================
-- V20260611_02: Bo sung ACCOUNTANT vao CHECK constraint cua bang staffs.
-- Target DB: PostgreSQL
--
-- WHY: Giong het V20260611_01 nhung o bang khac. Bang staffs do Hibernate
--   ddl-auto tao, kem CHECK mac dinh staffs_role_check liet ke cung enum StaffRole
--   tai thoi diem tao bang (RECEPTION, ACADEMIC, SALES, GATE_SCANNER). Sau do them
--   ACCOUNTANT (ke toan center/complex) vao enum NHUNG ddl-auto:update KHONG sua lai
--   CHECK da ton tai -> insert staff role ACCOUNTANT bi Postgres reject:
--     "new row for relation staffs violates check constraint staffs_role_check
--      Detail: Failing row contains (16, ..., ACCOUNTANT, 75)."
--
-- WHY drop IF EXISTS roi add lai (idempotent, khong phu thuoc moi truong da tao
--   constraint hay chua): tuong tu V20260604_03 / V20260611_01.
--
-- Danh sach phai DONG BO tuyet doi voi enum StaffRole.java (5 gia tri).
-- ============================================================================

ALTER TABLE staffs DROP CONSTRAINT IF EXISTS staffs_role_check;
ALTER TABLE staffs DROP CONSTRAINT IF EXISTS ck_staffs_role;

ALTER TABLE staffs ADD CONSTRAINT ck_staffs_role
    CHECK (role IN (
        'RECEPTION',
        'ACADEMIC',
        'SALES',
        'ACCOUNTANT',
        'GATE_SCANNER'
    ));
