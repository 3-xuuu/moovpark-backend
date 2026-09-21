-- ============================================================================
-- V20260721_02: Bo sung SYSTEM_SALES vao CHECK constraint cua user_roles.
-- Target DB: PostgreSQL
--
-- WHY: cung pattern V20260611_01 (SYSTEM_ACCOUNTANT). Hibernate ddl-auto:update
--   KHONG BAO GIO tu sua CHECK constraint da ton tai -> insert role moi bi
--   Postgres reject neu khong co migration nay.
--
-- SYSTEM_SALES khac role SALES (staff tenant, dung cho Center/Complex) — day la
-- user he thong MoovPark quan ly investment/deal portal, khong dung bang staffs
-- nen KHONG can dung migration staffs_role_check nhu V20260611_02.
--
-- Danh sach phai DONG BO tuyet doi voi enum UserRole.java (14 gia tri).
-- ============================================================================

ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS user_roles_roles_check;
ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS ck_user_roles_roles;

ALTER TABLE user_roles ADD CONSTRAINT ck_user_roles_roles
    CHECK (roles IN (
        'SYSTEM_ADMIN',
        'SYSTEM_ACCOUNTANT',
        'SYSTEM_SALES',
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
