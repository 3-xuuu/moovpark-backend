-- ============================================================================
-- V20260805_01: Chan tran so tin tuyen dung + so tin "gap" (urgent/hot) —
-- theo yeu cau nghiep vu: moi trung tam toi da 20 tin PUBLISHED, trong do
-- toi da 5 tin duoc danh dau "gap".
--
-- WHY dem theo PUBLISHED, khong dem DRAFT: trung tam duoc soan nhap thoai mai,
-- tran chi chan luc BAM DANG (PlanQuotaValidator.currentUsage doi sang
-- countByPartnerIdAndStatus(..., PUBLISHED) — xem JobPostServiceImpl.publishJobPost).
--
-- WHY ap dung DONG LOAT ca 4 goi (khong phan biet Trial/Professional/Plus)
-- thay vi giu -1 (unlimited) nhu truoc: day la rang buoc van hanh chung cho
-- moi trung tam, khong phai loi ich phan biet theo goi tra phi nhu HS/GV/lop.
-- Van giu cot trong plan_limits (khong hardcode trong code) de sau nay doi
-- theo goi ma khong dong code, dung mau da co (max_job_posts).
-- ============================================================================

ALTER TABLE plan_limits ADD COLUMN IF NOT EXISTS max_urgent_job_posts INT NOT NULL DEFAULT 5;

UPDATE plan_limits SET max_job_posts = 20;
UPDATE plan_limits SET max_urgent_job_posts = 5;
