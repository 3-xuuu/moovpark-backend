-- ============================================================================
-- V20260611_01: Bo sung SYSTEM_ACCOUNTANT + ACCOUNTANT vao CHECK constraint cua user_roles.
-- Target DB: PostgreSQL
--
-- WHY: Bang user_roles do Hibernate ddl-auto tao, kem CHECK constraint mac dinh
--   user_roles_roles_check liet ke cung cac gia tri enum UserRole tai thoi diem
--   tao bang. Sau do them 2 role ke toan (SYSTEM_ACCOUNTANT, ACCOUNTANT) vao enum
--   NHUNG Hibernate ddl-auto:update KHONG BAO GIO sua lai CHECK da ton tai
--   -> insert role moi bi Postgres reject:
--     "new row for relation user_roles violates check constraint user_roles_roles_check
--      Detail: Failing row contains (70, SYSTEM_ACCOUNTANT)."
--   (Cung loi pattern da xu ly o V20260604_03 cho revenue_ledger.)
--
-- WHY drop IF EXISTS roi add lai:
--   - user_roles_roles_check : ten mac dinh do Hibernate sinh (<table>_<column>_check).
--   - ck_user_roles_roles    : ten tuong minh ta tu dat, drop truoc cho idempotent.
--   Drop ca hai roi add 1 constraint ten tuong minh -> chay lai an toan, khong phu
--   thuoc moi truong nao da tung tao constraint.
--
-- Danh sach phai DONG BO tuyet doi voi enum UserRole.java (13 gia tri).
-- ============================================================================

ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS user_roles_roles_check;
ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS ck_user_roles_roles;

ALTER TABLE user_roles ADD CONSTRAINT ck_user_roles_roles
    CHECK (roles IN (
        'SYSTEM_ADMIN',
        'SYSTEM_ACCOUNTANT',
        'CENTER',
        'COMPLEX',
        'PARTNER',
        'RECEPTION',
        'ACADEMIC',
        'SALES',
        'ACCOUNTANT',
        'GATE_SCANNER',
        'TEACHER',
        'PARENT'
    ));
