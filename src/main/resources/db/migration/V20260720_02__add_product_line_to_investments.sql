-- Portal hai nhánh: MoovPark Center Licensing (park vật lý) vs MoovOS Franchise (phần mềm).
-- Backfill MOOVPARK_LICENSING vì toàn bộ dữ liệu hiện tại thuộc nhánh này (portal trước đây chỉ bán 1 sản phẩm).
ALTER TABLE investments
  ADD COLUMN product_line VARCHAR(32) NOT NULL DEFAULT 'MOOVPARK_LICENSING';

-- Riêng nhánh Licensing: nhà đầu tư đã có mặt bằng hay đang tìm. Nullable — nhánh Franchise không dùng.
ALTER TABLE investments
  ADD COLUMN premises_status VARCHAR(24);
