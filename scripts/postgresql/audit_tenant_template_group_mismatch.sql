-- Chỉ đọc. Liệt kê website đang lưu mẫu (hoặc nháp mẫu) của nhóm khác:
-- tổ hợp (COMPLEX) dùng CENTER/PLAYFUL, hoặc trung tâm (CENTER) dùng STANDARD/RESORT/FLAGSHIP.
-- Chạy TRƯỚC khi deploy bản khoá mẫu theo nhóm. Site có mau_dang_luu khác mau_sau_deploy sẽ đổi giao diện ngay khi backend lên.
SELECT p.id,
       p.name,
       p.slug,
       p.type,
       s.template_key                      AS mau_dang_luu,
       s.template_draft::jsonb ->> 'templateKey'  AS mau_nhap,
       -- Chỉ mẫu ĐANG LƯU sai nhóm mới đổi giao diện. Sai ở nháp thì trang đang chạy giữ nguyên.
       CASE WHEN p.type = 'COMPLEX' AND upper(s.template_key) IN ('STANDARD', 'RESORT', 'FLAGSHIP') THEN upper(s.template_key)
            WHEN p.type = 'CENTER' AND upper(s.template_key) IN ('CENTER', 'PLAYFUL') THEN upper(s.template_key)
            WHEN p.type = 'CENTER' THEN 'CENTER'
            ELSE COALESCE(p.complex_model::text, 'STANDARD') END AS mau_sau_deploy
FROM tenant_settings s
JOIN partners p ON p.id = s.partner_id
WHERE (p.type = 'COMPLEX' AND (upper(s.template_key) IN ('CENTER', 'PLAYFUL')
        OR upper(s.template_draft::jsonb ->> 'templateKey') IN ('CENTER', 'PLAYFUL')))
   OR (p.type = 'CENTER' AND (upper(s.template_key) IN ('STANDARD', 'RESORT', 'FLAGSHIP')
        OR upper(s.template_draft::jsonb ->> 'templateKey') IN ('STANDARD', 'RESORT', 'FLAGSHIP')))
ORDER BY p.type, p.id;
