-- Lý do cấp chứng chỉ cho học viên chưa đạt (NOT_COMPLETED) — chỉ có giá trị khi người cấp chủ động ghi đè (TC-B-06).
ALTER TABLE certificate_students ADD COLUMN eligibility_override_reason varchar(500);
