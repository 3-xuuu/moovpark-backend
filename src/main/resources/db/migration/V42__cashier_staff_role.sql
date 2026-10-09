-- V42 — Vai trò nhân viên mới: CASHIER (thu ngân quầy ví điểm, docs/WALLET_POINTS_PLAN.md §7.18).
--
-- Hibernate không tự sửa CHECK constraint đã có, nên thêm giá trị enum mới phải sửa tay (cùng cách V20260803_05 làm cho HR).
-- Danh sách phải khớp tuyệt đối enum UserRole (15 giá trị) và StaffRole (7 giá trị).

ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS user_roles_roles_check;
ALTER TABLE user_roles DROP CONSTRAINT IF EXISTS ck_user_roles_roles;
ALTER TABLE user_roles ADD CONSTRAINT ck_user_roles_roles CHECK (roles IN (
    'SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT', 'SYSTEM_SALES',
    'CENTER', 'COMPLEX', 'PARTNER',
    'RECEPTION', 'ACADEMIC', 'SALES', 'ACCOUNTANT', 'HR', 'GATE_SCANNER', 'CASHIER',
    'TEACHER', 'PARENT'));

ALTER TABLE staffs DROP CONSTRAINT IF EXISTS staffs_role_check;
ALTER TABLE staffs DROP CONSTRAINT IF EXISTS ck_staffs_role;
ALTER TABLE staffs ADD CONSTRAINT ck_staffs_role CHECK (role IN (
    'RECEPTION', 'ACADEMIC', 'SALES', 'ACCOUNTANT', 'HR', 'GATE_SCANNER', 'CASHIER'));
