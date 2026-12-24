-- Phong bì DocuSign của hợp đồng Affiliate và thoả thuận Master (hợp đồng nhà đầu tư giữ ở bảng investments).
CREATE TABLE contract_signings (
    id               BIGSERIAL PRIMARY KEY,
    kind             VARCHAR(32) NOT NULL,
    subject_id       BIGINT      NOT NULL,
    envelope_id      VARCHAR(64) NOT NULL UNIQUE,
    status           VARCHAR(32) NOT NULL,
    signer_name      TEXT        NOT NULL,
    signer_email     TEXT        NOT NULL,
    terms_json       TEXT        NOT NULL,
    sent_at          TIMESTAMP   NOT NULL,
    signer_signed_at TIMESTAMP,
    completed_at     TIMESTAMP
);
-- Mỗi hồ sơ chỉ có một phong bì đang chờ ký.
CREATE UNIQUE INDEX ux_contract_signings_open ON contract_signings (kind, subject_id)
    WHERE status NOT IN ('completed', 'declined', 'voided');
CREATE INDEX ix_contract_signings_subject ON contract_signings (kind, subject_id, id);

-- Bản PDF đã ký, giữ trong database (mã hoá ở tầng ứng dụng). Chỉ thêm dòng mới, không ghi đè.
CREATE TABLE signed_documents (
    id          BIGSERIAL PRIMARY KEY,
    kind        VARCHAR(32) NOT NULL,
    subject_id  BIGINT      NOT NULL,
    method      VARCHAR(16) NOT NULL,
    envelope_id VARCHAR(64) UNIQUE,
    content     TEXT        NOT NULL,
    sha256      VARCHAR(64) NOT NULL,
    created_at  TIMESTAMP   NOT NULL
);
CREATE INDEX ix_signed_documents_subject ON signed_documents (kind, subject_id, id);
