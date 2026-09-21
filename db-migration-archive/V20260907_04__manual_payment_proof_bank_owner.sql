-- Ai SỞ HỮU tài khoản nhận tiền thì người đó duyệt ảnh chuyển khoản.
--
-- WHY: partner_id trên bảng này là partner của NGUỒN (charge/top-up request) — có
-- thể là zone. Nhưng zone chưa khai STK riêng thì phụ huynh chuyển vào STK của
-- ROOT (fallback trong BankAccountServiceImpl.listActiveForPayment). Nếu vẫn cho
-- staff zone duyệt thì họ đang xác nhận "đã nhận tiền" vào một tài khoản mà họ
-- không xem được sao kê — duyệt nhầm là charge PAID / cộng buổi trong khi trung
-- tâm chưa nhận đồng nào. Cột này ghi lại partner sở hữu STK tại thời điểm nộp,
-- và hàng chờ duyệt được định tuyến theo nó.
--
-- WHY file mới thay vì sửa V20260907_03: migration đã ghi ra là coi như có thể đã
-- chạy ở DB dev nào đó — Flyway lệch checksum thì app không boot được.
ALTER TABLE manual_payment_proofs
    ADD COLUMN IF NOT EXISTS bank_owner_partner_id INTEGER;

-- Bảng vừa tạo ở V20260907_03 nên thực tế chưa có dòng nào; backfill cho chắc để
-- không dòng nào rơi khỏi mọi hàng chờ (NULL sẽ không khớp filter nào).
UPDATE manual_payment_proofs
SET bank_owner_partner_id = partner_id
WHERE bank_owner_partner_id IS NULL;

-- Hàng chờ của staff giờ lọc theo (bank_owner_partner_id, status).
CREATE INDEX IF NOT EXISTS ix_manual_proof_bank_owner_status
    ON manual_payment_proofs (bank_owner_partner_id, status);
