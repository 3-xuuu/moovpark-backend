-- Ví điểm W5b (docs/WALLET_POINTS_PLAN.md §7.11): tổ hợp / chuỗi trung tâm bật tắt từng kênh nạp và việc hoàn tiền.
-- Mặc định bật hết — giữ nguyên hành vi của chương trình đã có.
ALTER TABLE point_programs ADD COLUMN topup_gateway_enabled  boolean DEFAULT true NOT NULL;
ALTER TABLE point_programs ADD COLUMN topup_transfer_enabled boolean DEFAULT true NOT NULL;
ALTER TABLE point_programs ADD COLUMN topup_counter_enabled  boolean DEFAULT true NOT NULL;
ALTER TABLE point_programs ADD COLUMN refund_enabled         boolean DEFAULT true NOT NULL;
