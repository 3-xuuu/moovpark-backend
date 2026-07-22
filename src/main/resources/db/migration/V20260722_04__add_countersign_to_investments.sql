-- Ký/đóng dấu hợp đồng phía MoovPark (countersign) — sau khi investor đã ký điện tử.
ALTER TABLE investments ADD COLUMN countersigned_by BIGINT;
ALTER TABLE investments ADD COLUMN countersigned_at TIMESTAMP;
ALTER TABLE investments ADD COLUMN countersign_seal_url VARCHAR(500);
