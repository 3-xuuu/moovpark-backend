-- Ví điểm: bản dịch tự động cho tên hiện trong app (docs/WALLET_POINTS_PLAN.md §7.16).
-- Cùng mẫu với các cột *_i18n khác: JSON {"vi":"...","en":"..."} do TranslationListener ghi sau khi lưu; app chọn theo
-- ?lang=, thiếu bản dịch thì về tên gốc. Tên chụp trong đơn (point_order_items.name_snapshot) giữ nguyên ngôn ngữ gốc.
ALTER TABLE point_programs ADD COLUMN IF NOT EXISTS unit_name_i18n TEXT;
ALTER TABLE point_topup_packages ADD COLUMN IF NOT EXISTS name_i18n TEXT;
ALTER TABLE point_catalog_items ADD COLUMN IF NOT EXISTS name_i18n TEXT;
ALTER TABLE point_topup_campaigns ADD COLUMN IF NOT EXISTS name_i18n TEXT;
