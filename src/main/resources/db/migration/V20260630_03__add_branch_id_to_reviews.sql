-- branch_id = partner (zone/leaf) sở hữu target được đánh giá. Cho admin ZONE
-- thấy review thuộc lớp/buổi/GV của mình; root vẫn thấy hết qua partner_id.
ALTER TABLE reviews ADD COLUMN IF NOT EXISTS branch_id INTEGER;
CREATE INDEX IF NOT EXISTS idx_reviews_branch ON reviews (branch_id);
