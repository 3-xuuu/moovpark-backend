-- Yêu cầu huỷ đơn điểm quá 15 phút: thu ngân / lễ tân gửi, chủ / kế toán / chủ khu duyệt
-- (docs/WALLET_RECEIPTS_VAT_PLAN.md §6 Đợt E, chốt 4.4).
CREATE TABLE point_void_requests (
    id SERIAL PRIMARY KEY,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id),
    order_id INTEGER NOT NULL REFERENCES point_orders(id),
    -- Chụp người bán của đơn để chủ khu lọc "yêu cầu của khu mình" mà không phải join đơn.
    seller_node_id INTEGER NOT NULL REFERENCES partners(id),
    requested_by_user_id INTEGER NOT NULL REFERENCES users(id),
    reason VARCHAR(300) NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    decided_by_user_id INTEGER REFERENCES users(id),
    decided_at TIMESTAMP,
    decision_note VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- Một yêu cầu PENDING mỗi đơn: chặn bấm trùng / hai thu ngân cùng gửi ở tầng DB, không chỉ ở service.
CREATE UNIQUE INDEX ux_point_void_requests_pending_order ON point_void_requests(order_id) WHERE status = 'PENDING';
CREATE INDEX ix_point_void_requests_root_status ON point_void_requests(root_partner_id, status, created_at DESC);
CREATE INDEX ix_point_void_requests_requester ON point_void_requests(requested_by_user_id, created_at DESC);
