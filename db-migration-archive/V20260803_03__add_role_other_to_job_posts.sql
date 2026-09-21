-- ============================================================================
-- Tin tuyen dung cho vi tri KHONG thuoc vai tro he thong nao (bao ve, tap vu,
-- tro giang...). role_kind = 'OTHER', ten nhom that do trung tam tu go vao
-- role_other.
--
-- WHY khong bo han enum role_kind thanh text tu do: role_kind quyet dinh luc
--   Hire cap UserRole gi va sinh Teacher hay Staff (JobApplicationServiceImpl
--   #assignRole). Text tu do se lam luong do khong biet cap quyen gi, va filter
--   theo nhom o trang public mat tac dung (moi trung tam go mot kieu).
--   OTHER giu duoc ca hai: linh hoat ten hien thi + luong hire van xac dinh
--   (nguoi duyet chon vai tro he thong luc bam Trung tuyen).
-- ============================================================================

ALTER TABLE job_posts ADD COLUMN role_other VARCHAR(100);
