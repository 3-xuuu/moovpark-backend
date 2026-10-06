-- Gỡ ví tiền cũ của partner (docs/WALLET_POINTS_PLAN.md §7.16).
--
-- `wallets` / `wallet_transactions` (từ V0) là ví tiền của trường: nạp / rút / chuyển chỉ cộng trừ một con số, không
-- gắn cổng thanh toán, không sổ đúng nghĩa. Ví điểm (V22+) thay thế; không màn hình nào còn ghi vào hai bảng này và
-- `WalletController` (`/api/partners/{id}/wallet`) đã gỡ cùng đợt. Chỉ `wallet_transactions` trỏ khoá ngoại vào `wallets`.
--
-- KHÔNG HOÀN TÁC ĐƯỢC: dữ liệu hai bảng mất hẳn. Cần giữ thì sao lưu trước khi deploy
-- (pg_dump -t wallets -t wallet_transactions).
DROP TABLE IF EXISTS wallet_transactions;
DROP TABLE IF EXISTS wallets;
