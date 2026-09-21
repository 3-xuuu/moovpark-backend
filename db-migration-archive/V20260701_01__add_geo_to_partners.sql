-- Branch map: toa do dia ly cho moi partner/zone (chi nhanh).
-- PostgreSQL syntax. Nullable: zone chua dat toa do → khong hien tren map cong khai.
ALTER TABLE partners ADD COLUMN IF NOT EXISTS latitude   DOUBLE PRECISION;
ALTER TABLE partners ADD COLUMN IF NOT EXISTS longitude  DOUBLE PRECISION;
ALTER TABLE partners ADD COLUMN IF NOT EXISTS map_address VARCHAR(500);
ALTER TABLE partners ADD COLUMN IF NOT EXISTS province    VARCHAR(120);
ALTER TABLE partners ADD COLUMN IF NOT EXISTS district    VARCHAR(120);
