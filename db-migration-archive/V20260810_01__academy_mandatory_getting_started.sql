-- =============================================================================
-- MoovPark Academy — bật is_mandatory cho khoá "Bắt đầu với MoovPark"
--
-- BOI CANH: ACADEMY_PLAN.md Phase 5 dời onboarding gate sang academy_courses.
-- V20260806_02 migrate toàn bộ khoá cũ với is_mandatory=false (cố ý — chờ verify
-- trước khi bật). Từ đó tới nay OnboardingServiceImpl.getStatus() luôn trả
-- completed=true (fail-open, KHÔNG có khoá nào is_mandatory=true) → cổng CENTER
-- mới đang KHÔNG chặn ai trên prod.
--
-- Chọn 'tai-lieu-getting-started' làm khoá bắt buộc đầu tiên — đúng khoá gốc
-- (category 'getting-started') mà cổng train.moovpark.com cũ nhắm tới. Không
-- đụng các khoá khác; admin có thể bật thêm qua PUT /api/academy/admin/courses/{id}.
-- =============================================================================

UPDATE academy_courses
SET is_mandatory = true,
    updated_at    = NOW()
WHERE slug = 'tai-lieu-getting-started'
  AND is_mandatory = false;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- UPDATE academy_courses SET is_mandatory = false WHERE slug = 'tai-lieu-getting-started';
