-- T03: ghi nhận file tenant tải qua /api/upload để quota tăng thật sau upload.
-- Chat và file bài học đã có ledger riêng nên không ghi vào bảng này, tránh đếm đôi.
CREATE TABLE IF NOT EXISTS tenant_storage_objects (
    id                  SERIAL PRIMARY KEY,
    root_tenant_id      INTEGER NOT NULL,
    file_url            VARCHAR(1000) NOT NULL,
    file_size_bytes     BIGINT NOT NULL,
    upload_kind         VARCHAR(30) NOT NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_tenant_storage_file_url UNIQUE (file_url)
);

CREATE INDEX IF NOT EXISTS idx_tenant_storage_root
    ON tenant_storage_objects(root_tenant_id);
