-- Token huỷ thư báo giờ là HMAC ổn định theo id tìm kiếm (TalentAlertTokens), tính lại khi cần, không lưu: bỏ cột hash của V183.
DROP INDEX IF EXISTS ux_talent_saved_searches_token;
ALTER TABLE talent_saved_searches DROP COLUMN unsubscribe_token_hash;
