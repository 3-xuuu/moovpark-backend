-- ============================================================================
-- V20260718_01: Seed GỘP SẠCH catalog gói thuê bao — khớp 100% data prod hiện tại.
--
-- MỤC ĐÍCH: một file duy nhất, IDEMPOTENT, tái tạo đúng 3 gói ở trạng thái prod:
--     TRIAL · PROFESSIONAL · HYPER_LICENSING   (KHÔNG có Professional Plus — đã bỏ)
--
-- Giá trị lấy từ dump prod (HeidiSQL 2026-07-18):
--   • display "Hyper License" (không phải "Hyper Licensing").
--   • plan_pricing: CHỈ PROFESSIONAL có row — anchor list ×2 + promo 50%,
--     yearly explicit + student_block (per-500-HS billing).
--   • plan_limits: PROFESSIONAL.max_students = -2 (SENTINEL metered — billing theo
--     block 500 HS, KHÔNG phải giới hạn cứng), events=false, custom_domain=false.
--     TRIAL.max_bank_accounts = 1.
--
-- AN TOÀN (chạy được DB mới lẫn DB đã có data):
--   • subscription_plans: ON CONFLICT (code) DO UPDATE — cột catalog cấu trúc.
--   • plan_pricing: chỉ INSERT khi CHƯA có row đang hiệu lực (valid_to NULL).
--   • plan_limits: ON CONFLICT (plan_id) DO UPDATE (plan_id UNIQUE).
--   • features/features_i18n: chỉ seed khi CÒN TRỐNG → KHÔNG đè admin edit.
--   • KHÔNG đụng partners; KHÔNG tạo/xoá Professional Plus.
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. subscription_plans — 3 gói (bỏ Plus)
-- ────────────────────────────────────────────────────────────────────────────
-- WHY set features/features_i18n = '[]'/'{}' ngay trong INSERT (không dựa DEFAULT):
--   Trên DB fresh, cột do Hibernate ddl-auto tạo là NOT NULL NHƯNG KHÔNG có DB
--   DEFAULT → INSERT bỏ trống = null = vỡ constraint. Set rỗng ở đây, các UPDATE
--   bên dưới (guard rỗng) sẽ fill nội dung thật. ON CONFLICT KHÔNG đè features.
INSERT INTO subscription_plans (code, display_name, min_partners, is_purchasable, is_active, sort_order, features, features_i18n, created_at)
VALUES
    ('TRIAL',           'Trial',         1, false, true,  0, '[]'::jsonb, '{}'::jsonb, NOW()),
    ('PROFESSIONAL',    'Professional',  1, true,  true,  1, '[]'::jsonb, '{}'::jsonb, NOW()),
    ('HYPER_LICENSING', 'Hyper License', 1, false, true, 99, '[]'::jsonb, '{}'::jsonb, NOW())
ON CONFLICT (code) DO UPDATE SET
    display_name   = EXCLUDED.display_name,
    min_partners   = EXCLUDED.min_partners,
    is_purchasable = EXCLUDED.is_purchasable,
    is_active      = EXCLUDED.is_active,
    sort_order     = EXCLUDED.sort_order,
    updated_at     = NOW();

-- ────────────────────────────────────────────────────────────────────────────
-- 2. plan_pricing — CHỈ PROFESSIONAL (anchor 2026 + yearly explicit + student block)
--    base   list 4,800,000₫ / S$240 (24,000 cents)  — promo 50% → net 2,400,000 / S$120
--    extra  list 2,000,000₫ / S$100 (10,000 cents)  — promo 50% → net 1,000,000 / S$50
--    yearly list 48,000,000₫ / S$2400 (240,000)     — promo 50% → net 24M / S$1200
--    block  2,000,000₫ / S$100 (10,000) mỗi 500 HS
--    discount_percent = 50, yearly_discount_percent = 16.67
--    (TRIAL / HYPER không bán qua cổng → không seed pricing.)
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_pricing (
    plan_id,
    base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent,
    yearly_price_vnd, yearly_price_sgd_cents,
    student_block_price_vnd, student_block_price_sgd_cents,
    valid_from, valid_to, note, created_at
)
SELECT
    sp.id,
    4800000, 24000,
    2000000, 10000,
    50, 16.67,
    48000000, 240000,
    2000000, 10000,
    NOW(), NULL::timestamp,
    'Anchor 2026 — list 2x, promo 50%. Net 2.4M/S$120/mo, yearly 24M/S$1200 (2M/S$100/mo)', NOW()
FROM subscription_plans sp
WHERE sp.code = 'PROFESSIONAL'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing pp WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL);

-- ────────────────────────────────────────────────────────────────────────────
-- 3. plan_limits (upsert theo plan_id UNIQUE) — giá trị đúng prod
--   Gói            | HS | GV | NV | Lớp | CT | Bank | pass/event/recruit | banner/notif/cert | advRep/live/domain
--   TRIAL          |100 |  5 |  4 |  5  |  3 |   1  |  off/off/off       |  off/off/off      |  off/off/off
--   PROFESSIONAL   | -2 | -1 | -1 | -1  | -1 |  -1  |  on /off/on        |  on /on /on       |  on /on /off
--   HYPER_LICENSING| -1 | -1 | -1 | -1  | -1 |  -1  |  on /on /on        |  on /on /on       |  on /on /on
--   (PROFESSIONAL.max_students = -2 = SENTINEL metered — billing block 500 HS.)
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_limits (
    plan_id, max_students, max_teachers, max_staff, max_classes, max_programs, max_bank_accounts,
    allow_moovpass, allow_events, allow_recruitment,
    allow_banners, allow_notifications, allow_certificates,
    allow_advanced_reports, allow_live_sessions, allow_custom_domain,
    note, created_at
)
SELECT sp.id, 100, 5, 4, 5, 3, 1,
       false, false, false,
       false, false, false,
       false, false, false,
       'Clean seed 2026 (TRIAL)', NOW()
FROM subscription_plans sp WHERE sp.code = 'TRIAL'
UNION ALL
SELECT sp.id, -2, -1, -1, -1, -1, -1,
       true, false, true,
       true, true, true,
       true, true, false,
       'Clean seed 2026 (PROFESSIONAL)', NOW()
FROM subscription_plans sp WHERE sp.code = 'PROFESSIONAL'
UNION ALL
SELECT sp.id, -1, -1, -1, -1, -1, -1,
       true, true, true,
       true, true, true,
       true, true, true,
       'Clean seed 2026 (HYPER_LICENSING)', NOW()
FROM subscription_plans sp WHERE sp.code = 'HYPER_LICENSING'
ON CONFLICT (plan_id) DO UPDATE SET
    max_students           = EXCLUDED.max_students,
    max_teachers           = EXCLUDED.max_teachers,
    max_staff              = EXCLUDED.max_staff,
    max_classes            = EXCLUDED.max_classes,
    max_programs           = EXCLUDED.max_programs,
    max_bank_accounts      = EXCLUDED.max_bank_accounts,
    allow_moovpass         = EXCLUDED.allow_moovpass,
    allow_events           = EXCLUDED.allow_events,
    allow_recruitment      = EXCLUDED.allow_recruitment,
    allow_banners          = EXCLUDED.allow_banners,
    allow_notifications    = EXCLUDED.allow_notifications,
    allow_certificates     = EXCLUDED.allow_certificates,
    allow_advanced_reports = EXCLUDED.allow_advanced_reports,
    allow_live_sessions    = EXCLUDED.allow_live_sessions,
    allow_custom_domain    = EXCLUDED.allow_custom_domain,
    updated_at             = NOW();

-- ────────────────────────────────────────────────────────────────────────────
-- 4. features + features_i18n (6 ngôn ngữ) — text đúng prod, chỉ seed khi trống.
-- ────────────────────────────────────────────────────────────────────────────
-- TRIAL
UPDATE subscription_plans
SET features = '["Quản lý tối đa 100 học sinh","Tối đa 5 giáo viên & 4 nhân viên","Ứng dụng dành cho Giáo viên & Học sinh","Quản lý chương trình học cơ bản","Điểm danh & Lập lịch thông minh","Báo cáo học sinh cơ bản","Hỗ trợ qua email"]'::jsonb
WHERE code = 'TRIAL' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features_i18n = '{"en":["Manage up to 100 students","Up to 5 teachers & 4 staff","Apps for Teachers & Students","Basic Curriculum Management","Attendance & Smart Scheduling","Basic Student Reports","Email Support"],"id":["Kelola hingga 100 siswa","Hingga 5 guru & 4 staf","Aplikasi untuk Guru & Siswa","Manajemen Kurikulum Dasar","Kehadiran & Penjadwalan Cerdas","Laporan Siswa Dasar","Dukungan Email"],"ms":["Menguruskan sehingga 100 pelajar","Sehingga 5 guru & 4 kakitangan","Apl untuk Guru & Pelajar","Pengurusan Kurikulum Asas","Kehadiran & Penjadualan Pintar","Laporan Asas Pelajar","Sokongan E-mel"],"th":["จัดการนักเรียนได้สูงสุด 100 คน","ครูสูงสุด 5 คนและเจ้าหน้าที่ 4 คน","แอพสําหรับครูและนักเรียน","การจัดการหลักสูตรพื้นฐาน","การเข้างานและการจัดตารางเวลาอัจฉริยะ","รายงานเบื้องต้นของนักเรียน","การสนับสนุนทางอีเมล"],"vi":["Quản lý tối đa 100 học sinh","Tối đa 5 giáo viên & 4 nhân viên","Ứng dụng dành cho Giáo viên & Học sinh","Quản lý chương trình học cơ bản","Điểm danh & Lập lịch thông minh","Báo cáo học sinh cơ bản","Hỗ trợ qua email"],"zh":["管理最多100名学生","最多5名教师和4名工作人员","教师与学生应用程序","基础课程管理","出勤与智能排课","基础学生报告","电子邮件支持"]}'::jsonb
WHERE code = 'TRIAL' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);

-- PROFESSIONAL
UPDATE subscription_plans
SET features = '["Tất cả tính năng gói Dùng thử","Mở rộng quy mô lên đến 500 học sinh","Mở rộng lên đến 35 nhân sự","Tuyển dụng nhân sự","Thông báo tự động về App","Gọi video & phòng học trực tuyến","Tài khoản ngân hàng kết nối","Chứng chỉ học viên","Báo cáo học sinh nâng cao","Hỗ trợ Chat 24h"]'::jsonb
WHERE code = 'PROFESSIONAL' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features_i18n = '{"en":["All Trial plan features","Scaling up to 500 students","Expand up to 35 employees","Recruitment","Automatic App Notifications","Video Calling & Online Classes","Connected bank account","Practitioner Certificate","Advanced Student Reports","24-hour Chat Support"],"id":["Semua fitur paket Uji Coba","Menskalakan hingga 500 siswa","Memperluas hingga 35 karyawan","Rekrutmen","Pemberitahuan Aplikasi Otomatis","Panggilan Video & Kelas Online","Rekening bank yang terhubung","Sertifikat Praktisi","Laporan Siswa Lanjutan","Dukungan Obrolan 24 jam"],"ms":["Semua ciri pelan Percubaan","Meningkatkan kepada 500 pelajar","Kembangkan sehingga 35 pekerja","Pengambilan","Pemberitahuan Apl Automatik","Panggilan Video & Kelas Dalam Talian","Akaun bank yang disambungkan","Sijil Pengamal","Laporan Pelajar Lanjutan","Sokongan Sembang 24 jam"],"th":["ฟีเจอร์ทั้งหมดของแผนทดลองใช้","ปรับขนาดนักเรียนได้สูงสุด 500 คน","ขยายพนักงานได้สูงสุด 35 คน","การสรรหาบุคลากร","การแจ้งเตือนแอปอัตโนมัติ","วิดีโอคอลและชั้นเรียนออนไลน์","บัญชีธนาคารที่เชื่อมโยง","ใบรับรองผู้ประกอบวิชาชีพ","รายงานนักเรียนขั้นสูง","การสนับสนุนการแชทตลอด 24 ชั่วโมง"],"vi":["Tất cả tính năng gói Dùng thử","Mở rộng quy mô lên đến 500 học sinh","Mở rộng lên đến 35 nhân sự","Tuyển dụng nhân sự","Thông báo tự động về App","Gọi video & phòng học trực tuyến","Tài khoản ngân hàng kết nối","Chứng chỉ học viên","Báo cáo học sinh nâng cao","Hỗ trợ Chat 24h"],"zh":["所有试用计划功能","扩展至500名学生","员工人数扩展至35人","招募","自动应用通知","视频通话与在线课程","关联银行账户","执业证书","高级学生报告","24小时聊天支持"]}'::jsonb
WHERE code = 'PROFESSIONAL' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);

-- HYPER_LICENSING
UPDATE subscription_plans
SET features = '["Trọn bộ Moov OS (Enterprise) — đa chi nhánh + Dashboard CEO","Website + tên miền riêng (mẫu dựng sẵn)","MoovPass — soát vé, định danh không chạm","Moov AI tư vấn khóa học 24/7","Moov AI đánh giá học viên","Moov Wallet — thanh toán không tiền mặt","Fintech tự trích 5% doanh thu"]'::jsonb
WHERE code = 'HYPER_LICENSING' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features_i18n = '{"en":["Full Moov OS (Enterprise) — multi-affiliate + CEO Dashboard","Website + private domain name (pre-built template)","MoovPass — ticket control, touchless identification","Moov AI 24/7 course advisor","Moov AI Student Reviews","Moov Wallet — cashless payments","Fintech deducts 5% of revenue"],"id":["Full Moov OS (Enterprise) — multi-afiliasi + Dasbor CEO","Situs web + nama domain pribadi (template pra-bangun)","MoovPass — kontrol tiket, identifikasi tanpa sentuh","Penasihat kursus Moov AI 24/7","Ulasan Siswa Moov AI","Moov Wallet — pembayaran tanpa uang tunai","Fintech mengurangi 5% dari pendapatan"],"ms":["Full Moov OS (Enterprise) - berbilang ahli gabungan + Papan Pemuka CEO","Laman web + nama domain peribadi (templat pra-bina)","MoovPass — kawalan tiket, pengenalan tanpa sentuhan","Penasihat kursus Moov AI 24/7","Ulasan Pelajar Moov AI","Moov Wallet — pembayaran tanpa tunai","Fintech memotong 5% daripada hasil"],"th":["Full Moov OS (Enterprise) — แดชบอร์ดหลายบริษัทในเครือ + CEO","เว็บไซต์ + ชื่อโดเมนส่วนตัว (เทมเพลตที่สร้างไว้ล่วงหน้า)","MoovPass — การควบคุมตั๋ว การระบุตัวตนแบบไม่ต้องสัมผัส","ที่ปรึกษาหลักสูตร Moov AI 24/7","Moov AI บทวิจารณ์ของนักเรียน","Moov Wallet — การชําระเงินแบบไม่ใช้เงินสด","ฟินเทคหัก 5% ของรายได้"],"vi":["Trọn bộ Moov OS (Enterprise) — đa chi nhánh + Dashboard CEO","Website + tên miền riêng (mẫu dựng sẵn)","MoovPass — soát vé, định danh không chạm","Moov AI tư vấn khóa học 24/7","Moov AI đánh giá học viên","Moov Wallet — thanh toán không tiền mặt","Fintech tự trích 5% doanh thu"],"zh":["Full Moov OS（企业版）——多合作伙伴+CEO仪表盘","网站 + 私有域名（预建模板）","MoovPass — 票务控制，无接触身份识别","Moov AI 全天候课程顾问","Moov AI 学生评价","Moov钱包——无现金支付","金融科技公司扣除5%的收入"]}'::jsonb
WHERE code = 'HYPER_LICENSING' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);
