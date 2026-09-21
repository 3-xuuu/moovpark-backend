-- Deal Room MVP (mục 5.3/7.5, kế hoạch portal): bình luận theo ĐIỀU KHOẢN chọn từ mục lục
-- hợp đồng, KHÔNG bôi đen tự do ở đợt này — rẻ hơn ~70%, NegotiationModal hiện có
-- (category pricing|territory|duration|support) đã gần dạng này.
-- anchor_text chừa sẵn cho lớp bôi đen tự do sau này (đo nhu cầu thật rồi mới làm) —
-- không cần migration lại khi nâng cấp.
CREATE TABLE portal_document_comments (
  id BIGSERIAL PRIMARY KEY,
  investment_id INT NOT NULL REFERENCES investments(id) ON DELETE CASCADE,
  document_type VARCHAR(32) NOT NULL,
  clause_ref VARCHAR(64) NOT NULL,
  anchor_text TEXT,
  body TEXT NOT NULL,
  author_type VARCHAR(16) NOT NULL DEFAULT 'PARTNER',
  resolved BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_portal_doc_comments_investment ON portal_document_comments(investment_id, document_type);
