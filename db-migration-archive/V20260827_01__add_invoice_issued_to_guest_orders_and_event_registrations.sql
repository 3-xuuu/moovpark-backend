-- Theo dõi kế toán đã xuất VAT invoice cho yêu cầu chưa (invoice_requested=true
-- được lễ tân thu tại lúc confirm/approve, nhưng trước đây không ai xử lý tiếp).
ALTER TABLE guest_orders
    ADD COLUMN invoice_issued    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN invoice_issued_at TIMESTAMP;

ALTER TABLE event_registrations
    ADD COLUMN invoice_issued    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN invoice_issued_at TIMESTAMP;
