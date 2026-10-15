-- W10, đợt B: tách hẳn điểm nạp (PAID) và điểm thưởng (REWARD).
-- Dữ liệu cũ là món bán thông thường, nên backfill PAID. Hai cột accepts_bonus cũ được thay thế hoàn toàn.

ALTER TABLE point_catalog_items
    ADD COLUMN IF NOT EXISTS point_type varchar(10) DEFAULT 'PAID' NOT NULL;
UPDATE point_catalog_items SET point_type = 'PAID' WHERE point_type IS NULL;
ALTER TABLE point_catalog_items DROP CONSTRAINT IF EXISTS ck_point_catalog_items_point_type;
ALTER TABLE point_catalog_items ADD CONSTRAINT ck_point_catalog_items_point_type
    CHECK (point_type IN ('PAID', 'REWARD'));
ALTER TABLE point_catalog_items DROP COLUMN IF EXISTS accepts_bonus;

ALTER TABLE point_order_items
    ADD COLUMN IF NOT EXISTS point_type_snapshot varchar(10) DEFAULT 'PAID' NOT NULL;
UPDATE point_order_items SET point_type_snapshot = 'PAID' WHERE point_type_snapshot IS NULL;
ALTER TABLE point_order_items DROP CONSTRAINT IF EXISTS ck_point_order_items_point_type;
ALTER TABLE point_order_items ADD CONSTRAINT ck_point_order_items_point_type
    CHECK (point_type_snapshot IN ('PAID', 'REWARD'));
ALTER TABLE point_order_items DROP COLUMN IF EXISTS accepts_bonus;

ALTER TABLE point_orders
    ADD COLUMN IF NOT EXISTS point_type varchar(10) DEFAULT 'PAID' NOT NULL;
UPDATE point_orders SET point_type = 'PAID' WHERE point_type IS NULL;
ALTER TABLE point_orders DROP CONSTRAINT IF EXISTS ck_point_orders_point_type;
ALTER TABLE point_orders ADD CONSTRAINT ck_point_orders_point_type
    CHECK (point_type IN ('PAID', 'REWARD'));

CREATE INDEX IF NOT EXISTS ix_point_orders_root_type_time
    ON point_orders (root_partner_id, point_type, created_at DESC);
