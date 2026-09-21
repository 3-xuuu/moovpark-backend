-- ──────────────────────────────────────────────────────────────────────────
-- Custom Domain support cho tenant (CENTER/COMPLEX).
--
-- WHY 3 cot tach roi (khong nhet JSON):
--   custom_domain        = source of truth, CAN unique de chan 2 tenant claim
--                          cung 1 domain + index cho lookup host->slug.
--   custom_domain_status = state machine (PENDING/VERIFYING/ACTIVE/FAILED) — query
--                          truc tiep trong SQL (vd job retry) nen tach cot, khong JSON.
--   domain_verify_token  = random token user phai dat vao TXT record de chung minh
--                          so huu domain. Tach cot vi co the can index/rotate rieng.
--
-- DB la PostgreSQL → dung VARCHAR + partial unique index (chi unique khi NOT NULL,
-- tranh va cham hang loat NULL cua tenant chua gan domain).
-- ──────────────────────────────────────────────────────────────────────────

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS custom_domain        VARCHAR(255),
    ADD COLUMN IF NOT EXISTS custom_domain_status VARCHAR(30),
    ADD COLUMN IF NOT EXISTS domain_verify_token  VARCHAR(64);

-- Partial unique: NULL khong tham gia rang buoc → nhieu tenant chua gan van OK,
-- nhung 2 tenant khong duoc cung mot custom_domain (case-insensitive da normalize
-- ve lowercase o tang service truoc khi luu).
CREATE UNIQUE INDEX IF NOT EXISTS ux_partners_custom_domain
    ON partners (custom_domain)
    WHERE custom_domain IS NOT NULL;
