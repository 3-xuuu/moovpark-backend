-- Master Franchise: một đối tác độc quyền mỗi tỉnh/thành (chính sách Master Franchise, chốt 24/12/2026).
CREATE TABLE master_franchises (
    id BIGSERIAL PRIMARY KEY,
    investment_id INTEGER REFERENCES investments (id),
    name VARCHAR(255) NOT NULL,
    country VARCHAR(2) NOT NULL,
    province VARCHAR(120) NOT NULL,
    -- Tên tỉnh đã chuẩn hoá: "TP. Hồ Chí Minh" và "Ho Chi Minh" là một khu vực.
    province_key VARCHAR(120) NOT NULL,
    term_start DATE NOT NULL,
    term_end DATE NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_master_franchise_area ON master_franchises (country, province_key) WHERE status = 'ACTIVE';
-- Độc quyền và tài khoản chỉ khoá trong lúc còn hiệu lực: đối tác cũ có thể ký lại.
CREATE UNIQUE INDEX uq_master_franchise_account ON master_franchises (investment_id) WHERE status = 'ACTIVE';

CREATE TABLE master_locations (
    id BIGSERIAL PRIMARY KEY,
    master_id BIGINT NOT NULL REFERENCES master_franchises (id),
    -- Một điểm có thể chuyển sang Master kế nhiệm nên chỉ duy nhất trong từng Master.
    partner_id INTEGER NOT NULL REFERENCES partners (id),
    -- Thứ tự của điểm trong tỉnh: điểm 1 và 2 được miễn phí cấp phép.
    province_number INTEGER NOT NULL,
    opened_on DATE NOT NULL,
    license_fee_amount BIGINT,
    license_fee_currency VARCHAR(10),
    license_fee_collected_on DATE,
    UNIQUE (master_id, partner_id)
);
CREATE INDEX ix_master_locations_partner ON master_locations (partner_id);

-- Số tiền ở đơn vị chính của tiền tệ, cùng quy ước với royalty_periods.
CREATE TABLE master_earnings (
    id BIGSERIAL PRIMARY KEY,
    master_id BIGINT NOT NULL REFERENCES master_franchises (id),
    location_id BIGINT NOT NULL REFERENCES master_locations (id),
    type VARCHAR(16) NOT NULL,
    royalty_period_id BIGINT UNIQUE,
    period VARCHAR(7),
    base_amount BIGINT NOT NULL,
    percent NUMERIC(5, 2) NOT NULL,
    amount BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    paid_on DATE,
    created_at TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX ix_master_earnings_master ON master_earnings (master_id);
CREATE UNIQUE INDEX uq_master_earnings_license_fee ON master_earnings (location_id) WHERE type = 'LICENSE_FEE';
