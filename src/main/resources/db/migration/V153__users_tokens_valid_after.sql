-- Mốc "token phát hành trước thời điểm này không còn hiệu lực" cho từng tài khoản.
-- Đổi mật khẩu, reset mật khẩu và đăng xuất (/api/auth/token/revoke) đặt mốc này để thu hồi mọi phiên cũ
-- (access + refresh token) mà không cần bảng blacklist. NULL = chưa từng thu hồi.
ALTER TABLE users ADD COLUMN tokens_valid_after timestamptz;
