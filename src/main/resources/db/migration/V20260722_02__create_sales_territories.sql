-- Lãnh thổ sales — bảng nối, không nhét cột country vào users: 1 sales ôm nhiều
-- nước, 1 nước có thể nhiều sales. Chia lại vùng = thêm/xoá dòng, không sửa data cũ.
CREATE TABLE sales_territories (
    user_id BIGINT NOT NULL,
    country VARCHAR(2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, country)
);
CREATE INDEX idx_sales_territories_country ON sales_territories(country);
