-- Entry/Day Pass lưu tên trẻ + tên phụ huynh dưới dạng free-text (khách vãng lai không có account).
-- Session Pass tiếp tục dùng student_id/parent_id FK → JOIN lấy tên từ entity.
-- toKeySummary fallback: ưu tiên entity name → child_name/parent_name_snapshot.
ALTER TABLE moov_pass_keys
    ADD COLUMN child_name        VARCHAR(200),
    ADD COLUMN parent_name_snapshot VARCHAR(200);
