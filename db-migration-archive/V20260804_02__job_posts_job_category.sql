-- ============================================================================
-- job_posts: thay role_kind/role_other (enum JobRoleKind) bang job_category_id
-- (job_categories, xem V20260804_01). Ly do: sau khi co taxonomy 22 vi tri du
-- bao phu, enum JobRoleKind + nhanh OTHER (nguoi dang tin go tay ten nhom) la
-- du thua — moi vi tri thuc te da co category rieng, khong can "loai khac" nua.
--
-- WHY GIU job_category_id NULLABLE (khong ep NOT NULL ngay):
--   Data cu co the mang role_kind=OTHER (khong co mapping ro rang sang category
--   nao) — backfill khong the doan dung, ep NOT NULL se lam vo migration neu co
--   du 1 dong nhu vay. Rang buoc "bat buoc chon category" chuyen sang tang
--   application (CreateJobPostRequest @NotNull) cho tin MOI; tin cu con
--   job_category_id NULL thi admin tu ghe Sua gan lai.
--
-- WHY mapping ACADEMIC->RND_SPECIALIST va SALES->EDU_CONSULTANT la UOC LUONG,
--   KHONG chinh xac 1:1: JobRoleKind.ACADEMIC/SALES truoc day la nhom rong
--   ("Hoc vu"/"Kinh doanh" noi chung), con taxonomy moi tach nho hon (5 nganh
--   rieng trong SALES_MARKETING chang han). Chon dai dien gan nghia nhat.
--   Data hien tai con rat it (bang job_posts moi tao 2026-08-01) nen anh huong
--   thap — SAU MIGRATION admin nen ra soat lai tung tin cu, gan dung category.
-- ============================================================================

ALTER TABLE job_posts ADD COLUMN job_category_id INT REFERENCES job_categories(id);

UPDATE job_posts jp
SET job_category_id = jc.id
FROM job_categories jc
WHERE jc.code = CASE jp.role_kind
    WHEN 'TEACHER'      THEN 'TEACHER'
    WHEN 'RECEPTION'    THEN 'FRONT_DESK'
    WHEN 'ACADEMIC'     THEN 'RND_SPECIALIST'
    WHEN 'SALES'        THEN 'EDU_CONSULTANT'
    WHEN 'ACCOUNTANT'   THEN 'ACCOUNTANT_FINANCE'
    WHEN 'HR'           THEN 'HR_TRAINING'
    WHEN 'GATE_SCANNER' THEN 'SECURITY_GUARD'
    ELSE NULL -- OTHER — không map được, để NULL, admin tự gán lại.
  END;

CREATE INDEX IX_job_posts_job_category ON job_posts(job_category_id);

ALTER TABLE job_posts DROP COLUMN role_kind;
ALTER TABLE job_posts DROP COLUMN role_other;
