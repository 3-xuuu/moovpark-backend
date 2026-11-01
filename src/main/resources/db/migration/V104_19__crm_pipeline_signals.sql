-- Phase 4: tín hiệu phễu trên deal, bộ lọc dùng chung. Chỉ thêm cột có default/nullable và index; rollback an toàn.
-- Số V104_19 là tạm: kiểm flyway_schema_history trên prod trước khi merge.

-- Lịch sử giai đoạn của deal ghi thêm vì sao đổi (mã lý do mất), giá trị lúc đó và đổi từ đường nào
-- (DEAL = API deal, CONTACT = đường cũ PATCH /contacts/{id}/stage, SYSTEM = backfill).
ALTER TABLE crm_deal_stage_events ADD COLUMN reason_code VARCHAR(40);
ALTER TABLE crm_deal_stage_events ADD COLUMN value NUMERIC(14, 2);
ALTER TABLE crm_deal_stage_events ADD COLUMN via VARCHAR(12);

-- Bảng deal sắp theo "vào giai đoạn lúc nào" và đếm theo giai đoạn.
CREATE INDEX idx_crm_deals_stage_entered ON crm_deals (stage, stage_entered_at);

-- Bộ lọc chia sẻ cho cả đội (chỉ người tạo sửa/xoá), kèm mốc sửa gần nhất.
ALTER TABLE crm_saved_views ADD COLUMN shared BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE crm_saved_views ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT now();
