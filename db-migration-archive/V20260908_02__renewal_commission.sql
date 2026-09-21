-- =============================================================================
-- Hoa hồng tư vấn tái tục cho giáo viên
--
-- VẤN ĐỀ: PRD "Nâng cấp đề xuất" trang 10 hứa app Moov Network trả cho giáo
-- viên "hoa hồng tư vấn tái tục", nhưng hệ chưa có gì cả — ví giáo viên là ví
-- generic nạp/rút TAY, không sự kiện nào cộng tiền vào.
--
-- CÁCH LÀM: KHÔNG dựng đường tiền mới. Hoa hồng là một dòng COMMISSION trong
-- bảng lương — đúng chỗ mà V20260811_03 đã chừa sẵn (source_type /
-- source_ref_id / rule_percent / base_amount, và unique index
-- ux_payroll_item_source chống trả trùng khi một sự kiện bị phát lại).
--
-- WHY một tỉ lệ % cho cả trung tâm thay vì theo từng giáo viên?
--   Đây là chính sách của trung tâm, không phải điều khoản cá nhân. Đặt theo
--   từng giáo viên nghĩa là ai chưa được nhập số thì im lặng không được hưởng —
--   sai sót không phát ra tiếng. Một số cho cả cây thì hoặc bật cho tất cả,
--   hoặc tắt cho tất cả.
--
-- WHY DEFAULT 0 (tắt)?
--   Bật sẵn là tự ý phát sinh chi phí lương cho mọi trung tâm đang chạy. Trung
--   tâm nào muốn thì tự đặt số.
--
-- WHY nằm trên `partners` chứ không phải bảng cấu hình riêng?
--   Một con số, một chủ sở hữu (tenant gốc), không có lịch sử phiên bản. Bảng
--   riêng chỉ đáng khi cần versioning — mà bản thân dòng lương ĐÃ snapshot
--   rule_percent tại thời điểm ghi, nên đổi % không làm sai các kỳ đã chốt.
-- =============================================================================

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS renewal_commission_percent NUMERIC(5,2) NOT NULL DEFAULT 0;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE partners DROP COLUMN IF EXISTS renewal_commission_percent;
