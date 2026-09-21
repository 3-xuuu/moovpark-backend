-- Đối tác thành công (mục 10, kế hoạch portal): 1 CSM có thể phụ trách nhiều nhà đầu tư.
CREATE TABLE success_managers (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  email VARCHAR(150) NOT NULL,
  phone VARCHAR(50),
  avatar_url TEXT,
  sla_response_hours INT NOT NULL DEFAULT 24,
  created_at TIMESTAMP NOT NULL DEFAULT now()
);

-- "Khởi tạo trung tâm" (mục 7.2): admin bấm tay sau khi ký số + hồ sơ đủ điều kiện.
-- partner_id NULL = chưa khởi tạo; set 1 lần, không đảo ngược qua API (tenant thật đã sinh ra).
ALTER TABLE investments
  ADD COLUMN partner_id INT REFERENCES partners(id),
  ADD COLUMN initialized_at TIMESTAMP,
  ADD COLUMN success_manager_id BIGINT REFERENCES success_managers(id);

-- Quản lý phiên bản hợp đồng (mục 5.3, nâng cấp từ MVP bình luận theo điều khoản).
CREATE TABLE portal_document_versions (
  id BIGSERIAL PRIMARY KEY,
  investment_id INT NOT NULL REFERENCES investments(id) ON DELETE CASCADE,
  document_type VARCHAR(32) NOT NULL,
  version_no INT NOT NULL,
  file_url TEXT NOT NULL,
  uploaded_by VARCHAR(16) NOT NULL DEFAULT 'MOOV',
  change_note TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT now(),
  CONSTRAINT uq_investment_doc_version UNIQUE (investment_id, document_type, version_no)
);

CREATE INDEX idx_portal_doc_versions_investment ON portal_document_versions(investment_id, document_type);
