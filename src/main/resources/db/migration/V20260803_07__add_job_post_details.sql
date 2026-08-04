-- ============================================================================
-- Bo sung thong tin chi tiet cho tin tuyen dung.
--
-- Truoc do 1 tin chi co: chuc danh, nhom vai tro, loai hinh, luong, quoc gia,
-- tinh, mo ta, yeu cau, quyen loi. Trang chi tiet chi hien duoc 2 dong "Thong
-- tin nhanh" (loai hinh + quoc gia) — qua mong de ung vien quyet dinh nop ho so.
--
-- WHY khong dung cot san co cua partners cho dia chi: dia chi TRUNG TAM da co
--   o partners.address va se duoc tra kem trong PublicJobDetail. work_address
--   la dia chi NOI LAM VIEC that su cua vi tri nay — chi nhanh moi, co so 2,
--   hoac day o nhieu diem. De trong = lam viec tai dia chi trung tam.
--
-- expires_at DA TON TAI (tao tu V20260801_02) nhung chua bao gio duoc set:
--   form khong co o nhap, DTO khong mang field. Dot nay noi no vao UI.
-- ============================================================================

ALTER TABLE job_posts ADD COLUMN headcount INT;
ALTER TABLE job_posts ADD COLUMN work_address VARCHAR(255);
ALTER TABLE job_posts ADD COLUMN min_years_exp INT;
ALTER TABLE job_posts ADD COLUMN working_hours VARCHAR(255);
ALTER TABLE job_posts ADD COLUMN starts_on DATE;
ALTER TABLE job_posts ADD COLUMN contact_name VARCHAR(150);
ALTER TABLE job_posts ADD COLUMN contact_phone VARCHAR(50);
