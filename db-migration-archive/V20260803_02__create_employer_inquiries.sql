-- ============================================================================
-- Lead "trung tâm muốn đăng tin tuyển dụng" — talent.moovpark.com/employer.
--
-- WHY khong dung leads/franchise_inquiries: ca 2 bang deu bat buoc partner_id
--   (gan vao 1 tenant cu the). Lead nay la nguoi CHUA la khach MoovPark —
--   khong co partner_id nao de gan. Mirror muc dich franchise_inquiries nhung
--   o cap he thong (khong theo tenant).
-- ============================================================================

CREATE TABLE employer_inquiries (
    id SERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(255) NOT NULL,
    center_name VARCHAR(200) NOT NULL,
    phone VARCHAR(50),
    status VARCHAR(20) NOT NULL DEFAULT 'NEW', -- NEW | CONTACTED | CLOSED
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);
