-- Che token đã lỡ lưu trong audit_logs.query_string (xem AuditQueryRedactor): giá trị của tham số có tên chứa
-- token/secret/passw/pwd/signature/apikey/jwt/otp/payerid/authorization, hoặc đúng tên code/key/sig/auth, thành [REDACTED].
-- Chỉ sửa dòng có chứa tham số như vậy.
UPDATE audit_logs
SET query_string = regexp_replace(
        query_string,
        '(^|&)([^=&]*(token|secret|passw|pwd|signature|apikey|api_key|api-key|jwt|otp|payerid|authorization)[^=&]*=|(code|key|sig|auth)=)[^&]*',
        '\1\2[REDACTED]', 'gi')
WHERE query_string ~* '(^|&)([^=&]*(token|secret|passw|pwd|signature|apikey|api_key|api-key|jwt|otp|payerid|authorization)[^=&]*|code|key|sig|auth)=';
