-- ──────────────────────────────────────────────────────────────────────────
-- Meeting bookings — nhà đầu tư (portal) đặt lịch hẹn họp với MoovPark.
--
-- Thay thế tích hợp Zoom cũ bằng phòng live HybeLive (ProGuidePass): mỗi booking
-- reserve 1 phòng (code + deep link) qua REST POST /api/sessions, host (admin)
-- vào sau, investor join bằng code trên portal web.
--
-- WHY status VARCHAR (không enum DB): admin có thể thêm stage mới mà không cần
-- migration sửa CHECK constraint — đồng bộ pattern Investment.status.
-- investment_id NULL được: cho phép khách chưa-đăng-nhập đặt (Anonymous) nếu sau
-- này mở public; hiện chỉ investor đăng nhập gọi nên thường có giá trị.
-- DB là PostgreSQL.
-- ──────────────────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS meeting_bookings (
    id                  SERIAL PRIMARY KEY,
    investment_id       INTEGER,
    full_name           VARCHAR(150) NOT NULL,
    email               VARCHAR(255) NOT NULL,
    phone               VARCHAR(50),
    scheduled_at        TIMESTAMP    NOT NULL,
    duration_minutes    INTEGER      NOT NULL DEFAULT 30,
    note                TEXT,
    -- Phòng HybeLive reserve lúc đặt (audit). NULL nếu reserve thất bại (booking
    -- vẫn lưu để admin xử lý tay).
    hybelive_code       VARCHAR(64),
    hybelive_deep_link  VARCHAR(255),
    hybelive_join_url   VARCHAR(255),
    status              VARCHAR(32)  NOT NULL DEFAULT 'PENDING', -- PENDING|CONFIRMED|COMPLETED|CANCELLED
    created_at          TIMESTAMP    NOT NULL,
    updated_at          TIMESTAMP,
    CONSTRAINT fk_meeting_bookings_investment
        FOREIGN KEY (investment_id) REFERENCES investments (id) ON DELETE SET NULL
);

-- Admin list mới-nhất-trước.
CREATE INDEX IF NOT EXISTS ix_meeting_bookings_created ON meeting_bookings (created_at DESC);
-- Investor xem booking của mình theo email.
CREATE INDEX IF NOT EXISTS ix_meeting_bookings_email ON meeting_bookings (email);
