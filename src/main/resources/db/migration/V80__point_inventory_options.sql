ALTER TABLE point_catalog_items ADD COLUMN sku VARCHAR(80);
ALTER TABLE point_catalog_items ADD COLUMN barcode VARCHAR(120);
ALTER TABLE point_catalog_items ADD COLUMN track_stock BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE point_catalog_items ADD COLUMN stock_qty INTEGER NOT NULL DEFAULT 0;
ALTER TABLE point_catalog_items ADD COLUMN low_stock_threshold INTEGER NOT NULL DEFAULT 0;
ALTER TABLE point_catalog_items ADD COLUMN option_groups JSONB;

CREATE UNIQUE INDEX ux_point_catalog_root_sku
    ON point_catalog_items(root_partner_id, sku) WHERE sku IS NOT NULL;
CREATE UNIQUE INDEX ux_point_catalog_root_barcode
    ON point_catalog_items(root_partner_id, barcode) WHERE barcode IS NOT NULL;

ALTER TABLE point_order_items ADD COLUMN options_snapshot JSONB;
ALTER TABLE point_order_items ADD COLUMN note VARCHAR(200);

CREATE TABLE point_stock_movements (
    id SERIAL PRIMARY KEY,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id),
    seller_node_id INTEGER NOT NULL REFERENCES partners(id),
    item_id INTEGER NOT NULL REFERENCES point_catalog_items(id),
    movement_type VARCHAR(20) NOT NULL CHECK (movement_type IN ('IN', 'SALE', 'VOID_RETURN', 'ADJUST')),
    qty_delta INTEGER NOT NULL,
    qty_after INTEGER NOT NULL CHECK (qty_after >= 0),
    order_id INTEGER REFERENCES point_orders(id),
    user_id INTEGER REFERENCES users(id),
    note VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_point_stock_movements_item_created
    ON point_stock_movements(item_id, created_at DESC, id DESC);
