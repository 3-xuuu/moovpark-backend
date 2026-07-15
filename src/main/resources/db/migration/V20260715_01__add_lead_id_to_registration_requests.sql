-- Nối đơn đăng ký về lead nguồn để quy hoa hồng cho SALES lúc CONFIRMED (tiền thật)
-- và đối chiếu expectedValue (số sale hứa) vs doanh thu thu được. Nullable: đơn cũ +
-- đơn phụ huynh tự đăng ký (không qua sale) không có lead.
ALTER TABLE registration_requests ADD COLUMN lead_id INTEGER;
CREATE INDEX idx_registration_requests_lead_id ON registration_requests (lead_id);
