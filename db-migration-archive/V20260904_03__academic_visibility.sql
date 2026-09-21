-- Center kiem soat noi dung hoc thuat nao duoc hien tren trang public.
--
-- VAN DE: truy van public lay chuong trinh/khoa/bai hoc bang findByPartnerId KHONG loc gi
-- ca. Moi chuong trinh vua tao — ke ca ban nhap dang soan do — deu len web ngay lap tuc.
-- Center khong co bat ky cach nao de an mot muc.
--
-- CourseData.is_active KHONG giai quyet duoc viec nay: no chi loc BAN GHI CHI TIET, nen tat
-- di thi khoa hoc VAN hien ten tren web, chi mat anh va mo ta. Va khong man hinh nao goi
-- endpoint toggle do — no la code chet. Cot is_visible duoi day moi la co "hien/an" that su;
-- is_active giu nguyen y nghia hep cua no (ban ghi chi tiet co dang dung hay khong).
--
-- DEFAULT TRUE: du lieu dang chay phai hien y nhu truoc khi trien khai, khong duoc bien mat.

ALTER TABLE programs
    ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE courses
    ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE lessons
    ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN programs.is_visible IS
    'FALSE = an khoi trang public. Khong anh huong quyen xem trong admin.';
COMMENT ON COLUMN courses.is_visible IS
    'FALSE = an khoi trang public. Khac course_datas.is_active (chi la ban ghi chi tiet).';
COMMENT ON COLUMN lessons.is_visible IS
    'FALSE = an khoi danh sach bai hoc tren trang public.';

-- Ton trong y dinh cu: ai da tat course_data.is_active qua API thi coi nhu muon an khoa do.
-- Thuc te moi hang deu dang TRUE (service set cung khi tao, khong co UI nao doi), nen cau
-- nay gan nhu chac chan khong doi hang nao — de day cho truong hop DB co ban ghi le.
UPDATE courses c
SET is_visible = FALSE
FROM course_datas cd
WHERE cd.course_id = c.id
  AND cd.is_active = FALSE;
