-- Ký ngay trên web (vẽ chữ ký + mã OTP email) cho Affiliate và Master. Phong bì web có envelope_id dạng 'web-<uuid>'.
ALTER TABLE contract_signings
    ADD COLUMN otp_hash        VARCHAR(64),
    ADD COLUMN otp_sent_at     TIMESTAMP,
    ADD COLUMN otp_attempts    INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN signature_image TEXT,
    ADD COLUMN signer_ip       VARCHAR(128),
    ADD COLUMN signer_agent    VARCHAR(255),
    ADD COLUMN otp_sends       INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN countersigned_by VARCHAR(255),
    ADD COLUMN otp_window_at   TIMESTAMP,
    ADD COLUMN body_sha256     VARCHAR(64),
    ADD COLUMN version         BIGINT  NOT NULL DEFAULT 0;
