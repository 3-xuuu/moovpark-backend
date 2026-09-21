-- ============================================================================
-- staffs: cho phep nhan su KHONG co tai khoan dang nhap (needs_system_account
-- = false o job_categories — Bao mau/IT Support/Thu kho/Tap vu/Bao tri, xem
-- V20260804_01). Truoc gio staffs.user_id NOT NULL + moi thong tin (ten/email/
-- phone) lay tu User (Single Source of Truth) — khong the tao staff neu khong
-- co account. Nhom nghe nay chi la ban ghi nhan su (danh ba), khong can login,
-- ep tao account = cap quyen thua (vd tap vu thanh RECEPTION se thay duoc toan
-- bo hoc vien + thanh toan).
--
-- WHY user_id + role cung nullable: role (StaffRole) la QUYEN he thong — nhan
-- su khong tai khoan thi khong co quyen nao ca, KHONG duoc ep 1 gia tri StaffRole
-- gia tao (se lam sai lech thong ke theo role + rung chuong bao mat neu sau nay
-- co code doc nham role do la quyen that).
--
-- WHY them full_name/email/phone truc tiep tren staffs (thay vi bat buoc qua
-- User): fallback identity cho truong hop user_id NULL. Staff.getFullName()/
-- getEmail()/getPhone() (Java) se doc User truoc, khong co User thi doc cot nay.
-- ============================================================================

ALTER TABLE staffs ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE staffs ALTER COLUMN role DROP NOT NULL;

ALTER TABLE staffs ADD COLUMN full_name VARCHAR(150);
ALTER TABLE staffs ADD COLUMN email VARCHAR(255);
ALTER TABLE staffs ADD COLUMN phone VARCHAR(30);
