-- Hợp đồng Portal được điền từ hồ sơ thay vì gửi bản mẫu còn chỗ trống.
-- registered_address: trụ sở bên nhận; center_address: địa điểm trung tâm đã chốt (khác "khu vực đề xuất").
-- contract_terms: JSON các giá trị đã in vào bản đem ký, đóng băng lúc ký để sửa hồ sơ sau này không đổi hợp đồng cũ.
-- Cả ba đều mã hoá ở tầng ứng dụng như investments.address.
ALTER TABLE investments ADD COLUMN registered_address TEXT;
ALTER TABLE investments ADD COLUMN center_address TEXT;
ALTER TABLE investments ADD COLUMN contract_terms TEXT;
