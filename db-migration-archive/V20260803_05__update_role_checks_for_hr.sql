-- ============================================================================
-- Bo sung HR vao CHECK constraint cua user_roles + staffs.
-- Target DB: PostgreSQL
--
-- WHY: cung pattern V20260611_01/_02 (ACCOUNTANT), V20260721_02 (SYSTEM_SALES).
--   Hibernate ddl-auto:update KHONG BAO GIO tu sua CHECK constraint da ton tai
--   -> insert role moi bi Postgres reject neu khong co migration nay.
--
-- HR = nhan su tuyen dung (job_posts + ho so ung vien + phong van + hire) —
--   KHAC role SALES (pheu tuyen sinh phu huynh, bang leads). Xem
--   project_recruitment_hr_role.
--
-- Danh sach phai DONG BO tuyet doi voi enum UserRole.java (15 gia tri) /
--   StaffRole.java (6 gia tri).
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
        'HR',
        'GATE_SCANNER',
        'TEACHER',
        'PARENT'
    ));

ALTER TABLE staffs DROP CONSTRAINT IF EXISTS staffs_role_check;
ALTER TABLE staffs DROP CONSTRAINT IF EXISTS ck_staffs_role;

ALTER TABLE staffs ADD CONSTRAINT ck_staffs_role
    CHECK (role IN (
        'RECEPTION',
        'ACADEMIC',
        'SALES',
        'ACCOUNTANT',
        'HR',
        'GATE_SCANNER'
    ));
