-- ──────────────────────────────────────────────────────────────────────────
-- Investments: chuẩn hoá email + chống trùng email.
--
-- WHY: email investor KHÔNG có unique constraint → đăng ký/seed trùng tạo nhiều
-- dòng cùng email. Login findByEmail() vớ nhầm dòng cũ (hash khác) → "sai mật
-- khẩu" oan. Vá: lowercase email + xoá dòng trùng (giữ dòng tiến xa nhất) + thêm
-- UNIQUE index để chặn tái diễn từ gốc DB.
--
-- Bảng con tham chiếu investment_id (KHÔNG có FK cứng vì tạo bằng Hibernate
-- ddl-auto, dùng cột int trần): investment_journeys, investment_document_acceptances,
-- contract_negotiation_requests, physical_contract_uploads. investment_stage_logs
-- tham chiếu investment_journey_id (cháu). meeting_bookings có FK ON DELETE SET NULL.
-- → Xoá cháu trước, con sau, cuối cùng dòng investment thừa.
-- DB là PostgreSQL.
-- ──────────────────────────────────────────────────────────────────────────

-- 1. Chuẩn hoá email về lowercase + trim (gộp các bản trùng chỉ khác hoa/thường).
UPDATE investments SET email = lower(trim(email)) WHERE email IS NOT NULL;

-- 2. Xác định dòng "thừa" theo email: giữ dòng tiến xa nhất (current_stage cao
--    nhất), hoà thì giữ id lớn nhất; phần còn lại là loser cần xoá.
CREATE TEMP TABLE _inv_losers AS
SELECT id FROM (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY email
               ORDER BY current_stage DESC, id DESC
           ) AS rn
    FROM investments
    WHERE email IS NOT NULL
) ranked
WHERE rn > 1;

-- 3. Xoá dữ liệu con của các dòng loser (cháu trước, con sau).
DELETE FROM investment_stage_logs
 WHERE investment_journey_id IN (
     SELECT id FROM investment_journeys
      WHERE investment_id IN (SELECT id FROM _inv_losers)
 );
DELETE FROM investment_journeys             WHERE investment_id IN (SELECT id FROM _inv_losers);
DELETE FROM contract_negotiation_requests   WHERE investment_id IN (SELECT id FROM _inv_losers);
DELETE FROM investment_document_acceptances WHERE investment_id IN (SELECT id FROM _inv_losers);
DELETE FROM physical_contract_uploads       WHERE investment_id IN (SELECT id FROM _inv_losers);
-- meeting_bookings: FK ON DELETE SET NULL → tự nulls khi xoá investment bên dưới.

-- 4. Xoá dòng investment thừa.
DELETE FROM investments WHERE id IN (SELECT id FROM _inv_losers);

DROP TABLE _inv_losers;

-- 5. Chặn trùng email từ gốc DB.
CREATE UNIQUE INDEX IF NOT EXISTS ux_investments_email ON investments (email);
