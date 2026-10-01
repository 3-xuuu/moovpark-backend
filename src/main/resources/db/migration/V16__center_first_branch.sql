-- V16 — P4.7 (docs/ROLE_FUNCTION_MAP.md §11.8): mỗi CENTER có ít nhất một chi nhánh.
--
-- Trụ sở CENTER không vận hành lớp: ghi lớp/lịch/bảng giá phải chọn một chi nhánh
-- (ZoneScopeResolver). Trung tâm một cơ sở vì vậy phải tự tạo một "chi nhánh" rồi đổi qua lại
-- giữa 2 tài khoản. Từ P4.7, tạo CENTER là tạo luôn chi nhánh đầu tiên
-- (PartnerServiceImpl.createFirstBranch); migration này làm điều đó cho CENTER cũ chưa có chi
-- nhánh nào.
--
-- Chi nhánh backfill giống hệt chi nhánh tự tạo:
--   - tên = tên trung tâm, không tài khoản đăng nhập (user_id NULL), không email;
--   - người vận hành ROOT, % hoa hồng 0;
--   - công tắc = DelegatedCapability.firstBranchDefaults() (newBranchDefaults trừ
--     PREPARE_BRANCH_PAYROLL — chi nhánh không có login thì không tự chạy lương được).
--
-- Không chuyển dữ liệu cũ đang gắn ở trụ sở (lớp, học viên...) sang chi nhánh: chưa có user
-- thật (§9), và ghi lớp ở trụ sở đã bị chặn từ trước.
--
-- Chạy lại được: chỉ chèn cho CENTER chưa có node con nào.
-- is_verified đặt false (không NULL): entity map vào boolean nguyên thuỷ.

INSERT INTO partners (name, partner_type, parent_id, status, plan_name, source_lang, country,
                      operated_by, commission_percent, is_verified, delegated_capabilities,
                      created_at, updated_at)
SELECT c.name,
       'PARTNER',
       c.id,
       'ACTIVATE',
       COALESCE(c.plan_name, 'Trial'),
       c.source_lang,
       c.country,
       'ROOT',
       0,
       false,
       '["MANAGE_STAFF","MANAGE_RECRUITMENT","MANAGE_TEACHERS","MANAGE_STUDENTS","MANAGE_MOOVPASS","MANAGE_REPORTS","MANAGE_CERTIFICATES","MANAGE_NOTIFICATIONS"]',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
FROM partners c
WHERE c.partner_type = 'CENTER'
  AND c.parent_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM partners child WHERE child.parent_id = c.id);
