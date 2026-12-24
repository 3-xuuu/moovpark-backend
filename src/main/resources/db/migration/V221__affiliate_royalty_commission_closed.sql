-- Chốt 24/12/2026: Affiliate chỉ hưởng hoa hồng 1 lần trên gói Moov OS của khách mới.
-- Đóng các tỷ lệ chia royalty đang mở. Dòng hoa hồng đã ghi giữ nguyên.
UPDATE affiliate_rules
SET valid_to = GREATEST(now()::timestamp, valid_from)
WHERE product_line IN ('MOOVOS_FRANCHISE', 'MOOVPARK_LICENSING')
  AND (valid_to IS NULL OR valid_to > now());
