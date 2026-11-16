-- TC-C-17: xuất dữ liệu cá nhân của con là một yêu cầu có bản ghi và hạn tải.
CREATE TABLE IF NOT EXISTS data_export_requests (
    id SERIAL PRIMARY KEY,
    student_id INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    requested_by_parent_id INTEGER NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'READY' CHECK (status IN ('READY','EXPIRED')),
    expires_at TIMESTAMP NOT NULL,
    downloaded_at TIMESTAMP,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_data_export_requests_parent ON data_export_requests (requested_by_parent_id, created_at DESC);
