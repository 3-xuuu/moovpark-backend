-- CRM Phase 5: index cho thống kê mẫu thư và bộ lọc danh sách mẫu.
-- Track 5 chạy sau track D (V128,V129); V130 là chiến dịch v2, V131 là index mẫu thư.
--
-- WHY tách khỏi V130: V130 đã được nêu trong merge order của track 5; index mẫu thư độc lập với chiến dịch và có thể
-- rollback riêng. Chỉ thêm index, không đổi cột/dữ liệu.

-- GET /templates/{id}/stats đếm thư theo mẫu; trước đây bảng chỉ có index theo campaign/contact.
CREATE INDEX idx_crm_messages_template ON crm_messages (template_id) WHERE template_id IS NOT NULL;
-- Stats đếm chiến dịch theo mẫu (kể cả nháp) và tìm chiến dịch đang chạy.
CREATE INDEX idx_crm_campaigns_template ON crm_campaigns (template_id);
