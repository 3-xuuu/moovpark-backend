-- V41 — Ví điểm: doanh thu và hoá đơn lúc NẠP, bỏ hoàn tiền lẻ, phát điểm phúc lợi cho giáo viên
-- (docs/WALLET_POINTS_PLAN.md §7.17, chốt 2026-10-08).
--
-- Đổi mô hình tiền: trước đây nạp là tiền khách gửi trước, doanh thu ghi lúc tiêu. Từ nay nạp điểm là BÁN: tổ hợp ghi
-- doanh thu (dòng POINT_TOPUP) và kế toán xuất hoá đơn ngay lần nạp. Lúc tiêu, dòng của người bán (POINT_REDEMPTION,
-- MOOVPASS_TOPUP trả bằng điểm) vẫn ghi để đối soát với khu, kèm một dòng bù ÂM ở root (POINT_SPEND_OFFSET) — tổng
-- doanh thu của cây vẫn đúng bằng tiền đã thu.
--
-- Không dùng khối DO $$ ... $$ (xem V8): ScriptUtils của Spring cắt câu lệnh theo dấu chấm phẩy.

-- ─── Sổ doanh thu: loại dòng mới ─────────────────────────────────────────────────────────────
ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger ADD CONSTRAINT revenue_ledger_source_type_check CHECK (source_type IN (
    'REGISTRATION_FEE', 'MOOVPASS_STANDALONE', 'MOOVPASS_TOPUP', 'REGISTRATION_REVERSAL',
    'GUEST_ORDER', 'EVENT_TICKET', 'EVENT_TICKET_REVERSAL',
    'POINT_REDEMPTION', 'POINT_REDEMPTION_REVERSAL',
    'POINT_TOPUP', 'POINT_TOPUP_VOID', 'POINT_REFUND', 'POINT_SPEND_OFFSET', 'POINT_SPEND_OFFSET_REVERSAL'));

-- ─── Huỷ lần nạp nhầm ────────────────────────────────────────────────────────────────────────
-- Không phải hoàn tiền cho khách: nhân viên nạp sai người / sai gói thì chủ hoặc kế toán huỷ, bắt buộc lý do.
ALTER TABLE point_topups DROP CONSTRAINT IF EXISTS ck_point_topups_status;
ALTER TABLE point_topups ADD CONSTRAINT ck_point_topups_status CHECK (status IN ('PENDING', 'PAID', 'CANCELLED', 'VOIDED'));
ALTER TABLE point_topups ADD COLUMN IF NOT EXISTS voided_at timestamp without time zone;
ALTER TABLE point_topups ADD COLUMN IF NOT EXISTS voided_by_user_id integer;
ALTER TABLE point_topups ADD COLUMN IF NOT EXISTS void_reason varchar(300);

-- ─── Sổ điểm: loại dòng mới ──────────────────────────────────────────────────────────────────
-- TOPUP_VOID = huỷ lần nạp nhầm. STAFF_GRANT = điểm phúc lợi tháng của giáo viên.
ALTER TABLE point_ledger DROP CONSTRAINT IF EXISTS ck_point_ledger_entry_type;
ALTER TABLE point_ledger ADD CONSTRAINT ck_point_ledger_entry_type CHECK (entry_type IN (
    'TOPUP', 'BONUS_GRANT', 'REDEEM', 'REDEEM_VOID', 'REFUND', 'BONUS_EXPIRE', 'ADJUST', 'TOPUP_VOID', 'STAFF_GRANT'));

-- ─── Bỏ hoàn tiền lẻ ─────────────────────────────────────────────────────────────────────────
-- Khách không được hoàn tiền nạp. Chỉ còn đóng ví (PointCloseOutService) hoàn hàng loạt khi tổ hợp dừng chương trình.
ALTER TABLE point_programs DROP COLUMN IF EXISTS refund_enabled;

-- ─── Điểm phúc lợi giáo viên ─────────────────────────────────────────────────────────────────
-- Số điểm mỗi giáo viên nhận đầu mỗi tháng. NULL = tắt. Là điểm THƯỞNG: có hạn, không quy ra tiền, khu cho thuê không
-- nhận. Phúc lợi bằng hiện vật: kế toán kê khai thuế TNCN theo bảng kê (cột value).
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS staff_allowance_points integer;
ALTER TABLE point_programs ADD CONSTRAINT ck_point_programs_staff_allowance
    CHECK (staff_allowance_points IS NULL OR staff_allowance_points > 0);
