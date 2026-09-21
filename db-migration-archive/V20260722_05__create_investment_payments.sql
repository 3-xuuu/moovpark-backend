-- Thu tiền đầu tư — TÁCH khỏi hoá đơn subscription (subscription_invoices là hoá đơn
-- gói phần mềm của tenant ĐÃ vận hành, khác nghiệp vụ hoàn toàn với tiền đầu tư/CAPEX).
CREATE TABLE investment_payments (
    id BIGSERIAL PRIMARY KEY,
    investment_id INT NOT NULL,
    kind VARCHAR(32) NOT NULL,        -- DEPOSIT | LICENSE_FEE | SETUP_FEE | OTHER
    amount NUMERIC(18,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    paid_at TIMESTAMP,
    proof_url VARCHAR(500),
    note TEXT,
    recorded_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_investment_payments_investment ON investment_payments(investment_id);
