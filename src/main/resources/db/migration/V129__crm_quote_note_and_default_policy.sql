-- Phase D slice 2a: ghi chú trên báo giá + khung chiết khấu mặc định.
-- Additive: thêm cột nullable và một dòng seed idempotent, không sửa dữ liệu báo giá cũ.
-- Số V129 sau V128; Track 5 đã dời campaign sang V130 và template index V131, nên D merge trước với V128/V129.

-- Ghi chú tự do in ở chân báo giá (điều khoản, ưu đãi kèm theo). Nullable: báo giá cũ không có ghi chú vẫn hợp lệ.
ALTER TABLE crm_quotes ADD COLUMN note VARCHAR(1000);

-- Ảnh chụp pháp nhân/khách/deal tại lúc gửi. PDF của báo giá đã gửi đọc snapshot này, nên đổi tên khách sau đó không
-- làm bản khách đã nhận thay đổi.
ALTER TABLE crm_quotes ADD COLUMN document_snapshot JSONB;

-- Khung mặc định toàn cầu: rep không tự giảm giá, giám đốc duyệt tối đa 10%, cao hơn chuyển HQ.
-- Chỉ chèn khi CHƯA có khung toàn cầu: không ghi đè khung admin đã cấu hình, không tự nới quyền.
-- Đây là seed một lần của migration; admin xoá/sửa sau đó thì migration không chạy lại.
INSERT INTO crm_discount_policies (country, plan_id, rep_max_pct, manager_max_pct)
SELECT NULL, NULL, 0, 10
WHERE NOT EXISTS (
    SELECT 1 FROM crm_discount_policies WHERE country IS NULL AND plan_id IS NULL
);
