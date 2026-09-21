-- Lưu chữ ký điện tử của investor — trước đây signContract() nhận signature rồi VỨT,
-- không lưu gì (ip_address/user_agent trong bảng cũng bỏ trống). Không có bằng chứng
-- ai ký/lúc nào/từ đâu thì hợp đồng điện tử không có giá trị khi tranh chấp.
ALTER TABLE investment_document_acceptances ADD COLUMN signature_image TEXT;
