-- ============================================================================
-- V20260717_01: Seed GỘP SẠCH catalog gói thuê bao — trạng thái cuối 2026.
--
-- MỤC ĐÍCH:
--   Một file duy nhất, IDEMPOTENT, đảm bảo DB có đúng 3 gói ở trạng thái cuối:
--     TRIAL · PROFESSIONAL · HYPER_LICENSING
--   Thay cho việc lần theo chuỗi (seed 4 gói V20260525_01 → merge V20260620_01
--   → features i18n V20260623_03 → flags V20260623_05). Dùng khi tạo lại DB.
--
-- AN TOÀN (chạy được trên cả DB mới lẫn DB đã có dữ liệu):
--   • subscription_plans: ON CONFLICT (code) DO UPDATE — chỉ cột catalog cấu trúc.
--   • plan_pricing:       chỉ INSERT khi CHƯA có pricing đang hiệu lực (valid_to NULL).
--   • plan_limits:        ON CONFLICT (plan_id) DO UPDATE — plan_id là UNIQUE.
--   • features_i18n/features: chỉ seed khi CÒN TRỐNG ('{}' / '[]') → KHÔNG đè admin edit.
--   • KHÔNG đụng partners, KHÔNG xoá/deactivate row nào → không mất FK invoice lịch sử.
--
-- GIẢ ĐỊNH: bảng + cột đã tồn tại (các migration trước đã tạo). File này chỉ seed.
-- ============================================================================

-- ────────────────────────────────────────────────────────────────────────────
-- 1. subscription_plans — 3 gói (upsert theo code)
--    is_purchasable: chỉ PROFESSIONAL bán được. TRIAL/HYPER cấp thủ công.
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO subscription_plans (code, display_name, min_partners, is_purchasable, is_active, sort_order, created_at)
VALUES
    ('TRIAL',           'Trial',           1, false, true,  0, NOW()),
    ('PROFESSIONAL',    'Professional',    1, true,  true,  1, NOW()),
    ('HYPER_LICENSING', 'Hyper Licensing', 1, false, true, 99, NOW())
ON CONFLICT (code) DO UPDATE SET
    display_name   = EXCLUDED.display_name,
    min_partners   = EXCLUDED.min_partners,
    is_purchasable = EXCLUDED.is_purchasable,
    is_active      = EXCLUDED.is_active,
    sort_order     = EXCLUDED.sort_order,
    updated_at     = NOW();

-- ────────────────────────────────────────────────────────────────────────────
-- 2. plan_pricing — chỉ tạo pricing đang hiệu lực nếu CHƯA có (valid_to IS NULL)
--    PROFESSIONAL: base 2,400,000 VNĐ | S$120 (12,000 cents),
--                  extra/center 1,000,000 VNĐ | S$50 (5,000 cents), yearly 17%.
--    TRIAL / HYPER: 0 (không bán qua cổng).
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_pricing (
    plan_id, base_price_vnd, base_price_sgd_cents,
    extra_partner_price_vnd, extra_partner_price_sgd_cents,
    discount_percent, yearly_discount_percent,
    valid_from, valid_to, note, created_at
)
SELECT sp.id, 0, 0, 0, 0, 0, 0, NOW(), NULL::timestamp, 'Clean seed 2026 (TRIAL)', NOW()
FROM subscription_plans sp WHERE sp.code = 'TRIAL'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing pp WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL)
UNION ALL
SELECT sp.id, 2400000, 12000, 1000000, 5000, 0, 17, NOW(), NULL::timestamp, 'Clean seed 2026 (PROFESSIONAL)', NOW()
FROM subscription_plans sp WHERE sp.code = 'PROFESSIONAL'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing pp WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL)
UNION ALL
SELECT sp.id, 0, 0, 0, 0, 0, 0, NOW(), NULL::timestamp, 'Clean seed 2026 (HYPER_LICENSING)', NOW()
FROM subscription_plans sp WHERE sp.code = 'HYPER_LICENSING'
  AND NOT EXISTS (SELECT 1 FROM plan_pricing pp WHERE pp.plan_id = sp.id AND pp.valid_to IS NULL);

-- ────────────────────────────────────────────────────────────────────────────
-- 3. plan_limits — quota + feature toggle (upsert theo plan_id UNIQUE)
--   Gói            | HS  | GV | NV | Lớp | CT | Bank | pass/event/recruit | banner/notif/cert | advReport/live/domain
--   TRIAL          | 100 |  5 |  4 |   5 |  3 |   0  |  off/off/off       |  off/off/off      |  off/off/off
--   PROFESSIONAL   |  -1 | -1 | -1 |  -1 | -1 |  -1  |  on /on /on        |  on /on /on       |  on /on /off
--   HYPER_LICENSING|  -1 | -1 | -1 |  -1 | -1 |  -1  |  on /on /on        |  on /on /on       |  on /on /on
-- ────────────────────────────────────────────────────────────────────────────
INSERT INTO plan_limits (
    plan_id, max_students, max_teachers, max_staff, max_classes, max_programs, max_bank_accounts,
    allow_moovpass, allow_events, allow_recruitment,
    allow_banners, allow_notifications, allow_certificates,
    allow_advanced_reports, allow_live_sessions, allow_custom_domain,
    note, created_at
)
SELECT sp.id, 100, 5, 4, 5, 3, 0,
       false, false, false,
       false, false, false,
       false, false, false,
       'Clean seed 2026 (TRIAL)', NOW()
FROM subscription_plans sp WHERE sp.code = 'TRIAL'
UNION ALL
SELECT sp.id, -1, -1, -1, -1, -1, -1,
       true, true, true,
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
-- 4. features_i18n + features (6 ngôn ngữ) — CHỈ seed khi còn trống.
--    Không đè khi admin đã chỉnh (guard '{}' / IS NULL).
-- ────────────────────────────────────────────────────────────────────────────
UPDATE subscription_plans
SET features_i18n = '{
  "en": ["All Trial features included","1 operating center","Manage up to 100 students","Max 5 teachers & 4 staff","Teacher & Student App","Basic curriculum management","Basic reports"],
  "vi": ["1 trung tâm vận hành","Quản lý tối đa 100 học viên","Tối đa 5 giáo viên & 4 nhân viên","App cho Giáo viên & Học viên","Quản lý chương trình cơ bản","Báo cáo cơ bản"],
  "zh": ["1 个运营中心","最多管理 100 名学生","最多 5 名教师和 4 名员工","教师和学生应用程序","基础课程管理","基础报告"],
  "th": ["1 ศูนย์ปฏิบัติการ","จัดการนักเรียนสูงสุด 100 คน","ครูสูงสุด 5 คน และพนักงาน 4 คน","แอปพลิเคชันครูและนักเรียน","การจัดการหลักสูตรพื้นฐาน","รายงานพื้นฐาน"],
  "id": ["1 pusat operasional","Kelola hingga 100 siswa","Maksimal 5 guru & 4 staf","Aplikasi Guru & Siswa","Manajemen kurikulum dasar","Laporan dasar"],
  "ms": ["1 pusat operasi","Urus sehingga 100 pelajar","Maksimum 5 guru & 4 staf","Aplikasi Guru & Pelajar","Pengurusan kurikulum asas","Laporan asas"]
}'::jsonb
WHERE code = 'TRIAL' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);

UPDATE subscription_plans
SET features_i18n = '{
  "en": ["All Trial features","Max 500 students","Expand to 35 teachers & staff","Automated notifications","Advanced reports","24/7 Support"],
  "vi": ["Tất cả tính năng Trial","Tối đa 500 học viên","Mở rộng tới 35 giáo viên & nhân viên","Thông báo tự động","Báo cáo nâng cao","Hỗ trợ 24/7"],
  "zh": ["Trial 版本所有功能","最多 500 名学生","扩展至 35 名教师和员工","自动通知","高级报告","全天候支持"],
  "th": ["ฟีเจอร์ทั้งหมดของ Trial","นักเรียนสูงสุด 500 คน","ขยายเป็นครูและพนักงาน 35 คน","การแจ้งเตือนอัตโนมัติ","รายงานขั้นสูง","การสนับสนุน 24/7"],
  "id": ["Semua fitur Trial","Maksimal 500 siswa","Ekspansi hingga 35 guru & staf","Notifikasi otomatis","Laporan lanjutan","Dukungan 24/7"],
  "ms": ["Semua ciri Trial","Maksimum 500 pelajar","Kembangkan hingga 35 guru & staf","Pemberitahuan automatik","Laporan lanjutan","Sokongan 24/7"]
}'::jsonb
WHERE code = 'PROFESSIONAL' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);

UPDATE subscription_plans
SET features = '["All Trial features","Max 500 students","Expand to 35 teachers & staff","Automated notifications","Advanced reports","24/7 Support"]'::jsonb
WHERE code = 'PROFESSIONAL' AND (features IS NULL OR features = '[]'::jsonb);

UPDATE subscription_plans
SET features_i18n = '{
  "en": ["Full Moov OS (Enterprise) — multi-branch admin + real-time CEO dashboard","MoovPass — e-ticketing access, contactless student ID, schedule sync","Moov AI course advisor 24/7 — Web/social chatbot captures leads, closes deals","Moov AI student assessment — auto AI Progress Report sent to Parent App","Moov Wallet — cashless payment gateway, digitized on-site cash flow","Automated Fintech — auto reconciliation & 5% revenue auto-extraction"],
  "vi": ["Trọn bộ Moov OS (Enterprise) — quản trị đa chi nhánh + Dashboard CEO thời gian thực","MoovPass — soát vé điện tử, định danh không chạm, đồng bộ lịch học viên","Moov AI tư vấn khóa học 24/7 — chatbot Web/MXH thu lead, chốt deal tự động","Moov AI đánh giá học viên — tự xuất AI Progress Report gửi App phụ huynh","Moov Wallet — cổng thanh toán không tiền mặt, số hóa dòng tiền nội khu","Fintech tự động — đối soát & trích xuất 5% doanh thu tự động"],
  "zh": ["完整 Moov OS（企业版）— 多分支管理 + CEO 实时仪表盘","MoovPass — 电子检票、无接触学生身份识别、日程同步","Moov AI 课程顾问 24/7 — 网站/社媒聊天机器人获取线索、自动成交","Moov AI 学员评估 — 自动生成 AI 进度报告推送家长 App","Moov Wallet — 无现金支付网关，园区资金数字化","自动 Fintech — 自动对账并自动提取 5% 营收"],
  "th": ["Moov OS เต็มรูปแบบ (Enterprise) — จัดการหลายสาขา + แดชบอร์ด CEO เรียลไทม์","MoovPass — ระบบตั๋วอิเล็กทรอนิกส์ ระบุตัวตนนักเรียนแบบไร้สัมผัส ซิงค์ตารางเรียน","Moov AI ที่ปรึกษาคอร์ส 24/7 — แชทบอทบนเว็บ/โซเชียล เก็บลีดและปิดการขายอัตโนมัติ","Moov AI ประเมินนักเรียน — สร้างรายงานความก้าวหน้า AI ส่งตรงถึงแอปผู้ปกครอง","Moov Wallet — เกตเวย์ชำระเงินไร้เงินสด แปลงกระแสเงินสดในศูนย์เป็นดิจิทัล","Fintech อัตโนมัติ — กระทบยอดและหัก 5% ของรายได้อัตโนมัติ"],
  "id": ["Moov OS lengkap (Enterprise) — admin multi-cabang + dashboard CEO real-time","MoovPass — tiket elektronik, identitas siswa tanpa sentuh, sinkronisasi jadwal","Moov AI konsultan kursus 24/7 — chatbot Web/medsos tangkap lead, closing otomatis","Moov AI penilaian siswa — auto AI Progress Report ke App orang tua","Moov Wallet — gerbang pembayaran nontunai, digitalisasi arus kas internal","Fintech otomatis — rekonsiliasi & ekstraksi 5% pendapatan otomatis"],
  "ms": ["Moov OS lengkap (Enterprise) — pentadbiran berbilang cawangan + papan pemuka CEO masa nyata","MoovPass — tiket elektronik, pengenalan pelajar tanpa sentuh, penyegerakan jadual","Moov AI penasihat kursus 24/7 — chatbot Web/media sosial tangkap lead, tutup jualan automatik","Moov AI penilaian pelajar — auto AI Progress Report ke App ibu bapa","Moov Wallet — get pembayaran tanpa tunai, pendigitalan aliran tunai dalaman","Fintech automatik — rekonsiliasi & pengekstrakan 5% hasil automatik"]
}'::jsonb
WHERE code = 'HYPER_LICENSING' AND (features_i18n IS NULL OR features_i18n = '{}'::jsonb);

UPDATE subscription_plans
SET features = '["Full Moov OS (Enterprise) — multi-branch admin + real-time CEO dashboard","MoovPass — e-ticketing access, contactless student ID, schedule sync","Moov AI course advisor 24/7 — Web/social chatbot captures leads, closes deals","Moov AI student assessment — auto AI Progress Report sent to Parent App","Moov Wallet — cashless payment gateway, digitized on-site cash flow","Automated Fintech — auto reconciliation & 5% revenue auto-extraction"]'::jsonb
WHERE code = 'HYPER_LICENSING' AND (features IS NULL OR features = '[]'::jsonb);
