-- Lãnh thổ nhân sự (sales + accountant) — bảng nối, không nhét cột country vào users:
-- 1 người ôm nhiều nước, 1 nước có thể nhiều người cùng role. Chia lại vùng = thêm/xoá
-- dòng, không sửa data cũ. Cột `role` tách vùng sales khỏi vùng kế toán trong CÙNG bảng
-- vì luật lọc (assigned_sales_id = me OR country ∈ lãnh thổ me) giống hệt nhau cho cả
-- hai — 2 bảng riêng sẽ là 2 nơi phải nhớ sửa mỗi lần đổi luật.
CREATE TABLE staff_territories (
    user_id BIGINT NOT NULL,
    country VARCHAR(2) NOT NULL,
    role VARCHAR(24) NOT NULL DEFAULT 'SYSTEM_SALES',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, country, role)
);
CREATE INDEX idx_staff_territories_country ON staff_territories(country);
