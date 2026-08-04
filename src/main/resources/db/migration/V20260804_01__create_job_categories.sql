-- ============================================================================
-- job_categories — taxonomy nganh nghe/vi tri cho Staff + Teacher + Recruitment.
--
-- WHY bang, khong phai enum (nhu StaffRole/JobRoleKind hien co): 5 khoi x ~22
--   vi tri la data nghiep vu (co the them/bot theo yeu cau khach), khong phai
--   quyen he thong. Them 1 nganh moi = 1 INSERT, khong phai sua enum BE + 2
--   file types FE + 6 dict x 2 namespace + migration CHECK constraint (cai gia
--   da tra khi them StaffRole.ACCOUNTANT/HR truoc day).
--
-- WHY tach 2 truc (staffs giu nguyen cot `role`, them `job_category_id`):
--   `role` StaffRole = QUYEN he thong (Reception/Academic/Sales/Accountant/
--   HR/GateScanner) - da co san, khong dung. `job_category_id` = CHUC DANH
--   thuc te (vd "Bao ve", "Thu kho") - truoc day nam trong cot `position` go
--   tay, khong loc/thong ke duoc.
--
-- WHY track STAFF|TEACHER: mot so nganh (Giao vien, Tro giang, PT, HLV bo mon)
--   thuoc pool /admin/teachers (bang teachers rieng), KHONG phai staffs. FE
--   dung cot nay de biet form nao hien (Them Staff vs Them Teacher).
--
-- WHY default_staff_role NULL cho 1 so nganh (Bao mau/IT Support/Thu kho/Tap
--   vu/Bao tri): khong co StaffRole nao khop dung ngu nghia — ep chon se la
--   cap quyen thua (vd tap vu thanh RECEPTION se thay duoc toan bo hoc vien +
--   thanh toan). needs_system_account=false cho nhom nay: staff loai nay CHUA
--   co User/login, chi la ban ghi nhan su (danh ba). Form tao staff se an o
--   email/role khi chon 1 category co needs_system_account=false.
--
-- WHY name_i18n JSON map (mirror Faq.questionI18n qua JsonMapConverter) thay vi
--   bang job_category_translations rieng: day la master data he thong admin
--   quan tri (KHONG phai content tenant tu go roi cho may dich nhu Faq/Blog) —
--   ban dich da co san, khong can hang doi dich may + review. 1 cot JSON du,
--   khong can bang + repository + service rieng.
-- ============================================================================

CREATE TABLE job_categories (
    id SERIAL PRIMARY KEY,
    group_code VARCHAR(30) NOT NULL,           -- ACADEMIC_TRAINING | SALES_MARKETING | OPERATIONS_CS | ADMIN_BACKOFFICE | FACILITIES_SECURITY
    code VARCHAR(40) NOT NULL UNIQUE,
    slug VARCHAR(60) NOT NULL UNIQUE,          -- URL facet SEO: /viec-lam/nganh/{slug}
    name VARCHAR(200) NOT NULL,                -- Ban goc (vi) — dung khi name_i18n thieu key
    name_i18n TEXT,                            -- {"vi":"...","en":"...","zh":"...","th":"...","id":"...","ms":"..."}
    track VARCHAR(10) NOT NULL DEFAULT 'STAFF',        -- STAFF | TEACHER
    default_staff_role VARCHAR(20),                    -- StaffRole goi y luc tao/hire — NULL neu track=TEACHER hoac khong role nao khop
    needs_system_account BOOLEAN NOT NULL DEFAULT TRUE, -- false = khong tao User/login (nhan su thuan, vd tap vu/bao tri)
    sort_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);
CREATE INDEX IX_job_categories_group ON job_categories(group_code, sort_order);

-- ── Khoi 1: Giang day, Dao tao & Chuyen mon (track=TEACHER tru RND) ─────────
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('ACADEMIC_TRAINING', 'TEACHER', 'giao-vien', 'Giáo viên',
 '{"vi":"Giáo viên","en":"Teacher","zh":"教师","th":"ครู","id":"Guru","ms":"Guru"}',
 'TEACHER', NULL, TRUE, 10),
('ACADEMIC_TRAINING', 'TEACHING_ASSISTANT', 'tro-giang', 'Trợ giảng',
 '{"vi":"Trợ giảng","en":"Teaching Assistant","zh":"助教","th":"ผู้ช่วยครู","id":"Asisten Guru","ms":"Pembantu Guru"}',
 'TEACHER', NULL, TRUE, 20),
('ACADEMIC_TRAINING', 'PERSONAL_TRAINER', 'hlv-ca-nhan', 'Huấn luyện viên cá nhân (PT)',
 '{"vi":"Huấn luyện viên cá nhân (PT)","en":"Personal Trainer","zh":"私人教练","th":"เทรนเนอร์ส่วนตัว","id":"Pelatih Pribadi","ms":"Jurulatih Peribadi"}',
 'TEACHER', NULL, TRUE, 30),
('ACADEMIC_TRAINING', 'SPORT_COACH', 'hlv-bo-mon', 'Huấn luyện viên bộ môn',
 '{"vi":"Huấn luyện viên bộ môn","en":"Sports Coach","zh":"运动教练","th":"โค้ชกีฬา","id":"Pelatih Olahraga","ms":"Jurulatih Sukan"}',
 'TEACHER', NULL, TRUE, 40),
('ACADEMIC_TRAINING', 'RND_SPECIALIST', 'chuyen-gia-rnd', 'Chuyên gia R&D chương trình',
 '{"vi":"Chuyên gia R&D chương trình","en":"Curriculum R&D Specialist","zh":"课程研发专员","th":"ผู้เชี่ยวชาญวิจัยและพัฒนาหลักสูตร","id":"Spesialis R&D Kurikulum","ms":"Pakar R&D Kurikulum"}',
 'STAFF', 'ACADEMIC', TRUE, 50);

-- ── Khoi 2: Kinh doanh & Marketing (default_staff_role SALES) ──────────────
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('SALES_MARKETING', 'EDU_CONSULTANT', 'tu-van-tuyen-sinh', 'Tư vấn tuyển sinh',
 '{"vi":"Tư vấn tuyển sinh","en":"Education Consultant","zh":"招生顾问","th":"ที่ปรึกษาการศึกษา","id":"Konsultan Pendidikan","ms":"Perunding Pendidikan"}',
 'STAFF', 'SALES', TRUE, 10),
('SALES_MARKETING', 'MARKETING_COMMS', 'marketing-truyen-thong', 'Marketing & Truyền thông',
 '{"vi":"Marketing & Truyền thông","en":"Marketing & Communications","zh":"市场营销与传播","th":"การตลาดและสื่อสาร","id":"Marketing & Komunikasi","ms":"Pemasaran & Komunikasi"}',
 'STAFF', 'SALES', TRUE, 20),
('SALES_MARKETING', 'SALES_TICKETING', 'ban-hang-ban-ve', 'Bán hàng / Bán vé',
 '{"vi":"Bán hàng / Bán vé","en":"Sales / Ticketing","zh":"销售/票务","th":"ฝ่ายขาย/จำหน่ายบัตร","id":"Penjualan/Tiket","ms":"Jualan/Tiket"}',
 'STAFF', 'SALES', TRUE, 30),
('SALES_MARKETING', 'EVENT_COORDINATOR', 'to-chuc-su-kien', 'Tổ chức sự kiện',
 '{"vi":"Tổ chức sự kiện","en":"Event Coordinator","zh":"活动协调员","th":"ผู้ประสานงานกิจกรรม","id":"Koordinator Acara","ms":"Penyelaras Acara"}',
 'STAFF', 'SALES', TRUE, 40),
('SALES_MARKETING', 'BIZ_DEV_MANAGER', 'quan-ly-phat-trien-kd', 'Quản lý phát triển kinh doanh',
 '{"vi":"Quản lý phát triển kinh doanh","en":"Business Development Manager","zh":"业务拓展经理","th":"ผู้จัดการพัฒนาธุรกิจ","id":"Manajer Pengembangan Bisnis","ms":"Pengurus Pembangunan Perniagaan"}',
 'STAFF', 'SALES', TRUE, 50);

-- ── Khoi 3: Van hanh & Dich vu khach hang ───────────────────────────────────
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('OPERATIONS_CS', 'FRONT_DESK', 'le-tan-thu-ngan', 'Lễ tân / Thu ngân',
 '{"vi":"Lễ tân / Thu ngân","en":"Front Desk / Cashier","zh":"前台/收银","th":"พนักงานต้อนรับ/แคชเชียร์","id":"Resepsionis/Kasir","ms":"Kaunter Depan/Juruwang"}',
 'STAFF', 'RECEPTION', TRUE, 10),
('OPERATIONS_CS', 'CUSTOMER_SUCCESS', 'cham-soc-khach-hang', 'Chăm sóc khách hàng',
 '{"vi":"Chăm sóc khách hàng","en":"Customer Success","zh":"客户成功","th":"ฝ่ายดูแลลูกค้า","id":"Layanan Pelanggan","ms":"Kejayaan Pelanggan"}',
 'STAFF', 'RECEPTION', TRUE, 20),
('OPERATIONS_CS', 'PLAYGROUND_GUIDE', 'huong-dan-vien-khu-vui-choi', 'Hướng dẫn viên khu vui chơi',
 '{"vi":"Hướng dẫn viên khu vui chơi","en":"Playground Guide","zh":"游乐区引导员","th":"ไกด์สนามเด็กเล่น","id":"Pemandu Area Bermain","ms":"Pemandu Kawasan Permainan"}',
 'STAFF', 'GATE_SCANNER', TRUE, 30),
('OPERATIONS_CS', 'NANNY_CAREGIVER', 'bao-mau', 'Bảo mẫu',
 '{"vi":"Bảo mẫu","en":"Nanny / Caregiver","zh":"保育员","th":"พี่เลี้ยงเด็ก","id":"Pengasuh Anak","ms":"Penjaga Kanak-kanak"}',
 'STAFF', NULL, FALSE, 40),
-- Center Manager: chua co StaffRole rieng dung ngu nghia — map tam ACADEMIC
-- (quyen rong nhat trong staff hien co). Xem [[project_staff_taxonomy]] neu
-- sau nay tach StaffRole.MANAGER rieng.
('OPERATIONS_CS', 'CENTER_MANAGER', 'quan-ly-trung-tam', 'Quản lý Trung tâm / Resort',
 '{"vi":"Quản lý Trung tâm / Resort","en":"Center / Resort Manager","zh":"中心/度假村经理","th":"ผู้จัดการศูนย์/รีสอร์ท","id":"Manajer Pusat/Resor","ms":"Pengurus Pusat/Resort"}',
 'STAFF', 'ACADEMIC', TRUE, 50);

-- ── Khoi 4: Hanh chinh & Hau can ────────────────────────────────────────────
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('ADMIN_BACKOFFICE', 'ACCOUNTANT_FINANCE', 'ke-toan-tai-chinh', 'Kế toán / Tài chính',
 '{"vi":"Kế toán / Tài chính","en":"Accounting / Finance","zh":"会计/财务","th":"บัญชี/การเงิน","id":"Akuntansi/Keuangan","ms":"Perakaunan/Kewangan"}',
 'STAFF', 'ACCOUNTANT', TRUE, 10),
('ADMIN_BACKOFFICE', 'HR_TRAINING', 'nhan-su-dao-tao', 'Nhân sự & Đào tạo nội bộ',
 '{"vi":"Nhân sự & Đào tạo nội bộ","en":"HR & Internal Training","zh":"人力资源与内部培训","th":"ฝ่ายบุคคลและฝึกอบรมภายใน","id":"SDM & Pelatihan Internal","ms":"Sumber Manusia & Latihan Dalaman"}',
 'STAFF', 'HR', TRUE, 20),
('ADMIN_BACKOFFICE', 'IT_SUPPORT', 'ho-tro-ky-thuat-it', 'Hỗ trợ kỹ thuật IT',
 '{"vi":"Hỗ trợ kỹ thuật IT","en":"IT Support","zh":"IT支持","th":"ฝ่ายสนับสนุนไอที","id":"Dukungan TI","ms":"Sokongan IT"}',
 'STAFF', NULL, FALSE, 30),
('ADMIN_BACKOFFICE', 'WAREHOUSE_KEEPER', 'thu-kho', 'Thủ kho / Quản lý vật tư',
 '{"vi":"Thủ kho / Quản lý vật tư","en":"Warehouse Keeper","zh":"仓库管理员","th":"เจ้าหน้าที่คลังสินค้า","id":"Penjaga Gudang","ms":"Penjaga Stor"}',
 'STAFF', NULL, FALSE, 40);

-- ── Khoi 5: Co so vat chat & An ninh ─────────────────────────────────────────
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('FACILITIES_SECURITY', 'SECURITY_GUARD', 'bao-ve-an-ninh', 'Bảo vệ / An ninh',
 '{"vi":"Bảo vệ / An ninh","en":"Security Guard","zh":"保安","th":"เจ้าหน้าที่รักษาความปลอดภัย","id":"Petugas Keamanan","ms":"Pengawal Keselamatan"}',
 'STAFF', 'GATE_SCANNER', TRUE, 10),
('FACILITIES_SECURITY', 'JANITOR', 'tap-vu-ve-sinh', 'Tạp vụ / Dọn vệ sinh',
 '{"vi":"Tạp vụ / Dọn vệ sinh","en":"Janitor / Cleaner","zh":"保洁员","th":"แม่บ้าน/พนักงานทำความสะอาด","id":"Petugas Kebersihan","ms":"Petugas Kebersihan"}',
 'STAFF', NULL, FALSE, 20),
('FACILITIES_SECURITY', 'MAINTENANCE_TECH', 'bao-tri-ky-thuat', 'Bảo trì kỹ thuật',
 '{"vi":"Bảo trì kỹ thuật","en":"Maintenance Technician","zh":"维修技术员","th":"ช่างซ่อมบำรุง","id":"Teknisi Pemeliharaan","ms":"Juruteknik Penyelenggaraan"}',
 'STAFF', NULL, FALSE, 30);

-- staffs.job_category_id — truc CHUC DANH, tach khoi `role` (truc QUYEN, giu
-- nguyen). NULL = chua gan (data cu), admin gan dan qua UI moi.
ALTER TABLE staffs ADD COLUMN job_category_id INT REFERENCES job_categories(id);
CREATE INDEX IX_staffs_job_category ON staffs(job_category_id);

-- teachers.job_category_id — loc /admin/teachers theo GV STEM / PT / HLV Boi...
ALTER TABLE teachers ADD COLUMN job_category_id INT REFERENCES job_categories(id);
CREATE INDEX IX_teachers_job_category ON teachers(job_category_id);
