-- Chính sách cấp phép mới (24/12/2026): đối tác chỉ trả phí cấp phép và royalty 5%. Moov OS nằm trong royalty,
-- kích hoạt hệ thống nằm trong phí cấp phép, nên không còn phí phần mềm theo năm và phí thiết lập.
-- Thêm phiên bản giả định mới thay vì sửa bản cũ: kịch bản đã lưu vẫn trỏ đúng bản nó được tính.
INSERT INTO portal_roi_assumption_sets (product_line, model_key, country, currency, version, config_json)
SELECT DISTINCT ON (model_key, country)
       product_line, model_key, country, currency, version + 1,
       jsonb_set(jsonb_set(config_json::jsonb, '{saasFeeAnnual}', '0'), '{setupFee}', '0')::text
FROM portal_roi_assumption_sets
WHERE product_line = 'MOOVPARK_LICENSING' AND active
ORDER BY model_key, country, version DESC
ON CONFLICT (product_line, model_key, country, version) DO NOTHING;
