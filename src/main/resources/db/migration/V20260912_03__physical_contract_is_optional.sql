-- A wet-ink scan is an optional archive copy, not a sixth onboarding stage.
-- Only repair records that demonstrably reached stage 6 through this upload and
-- have no tenant yet; a real go-live always requires partner_id to be present.
UPDATE investments i
SET current_stage = 5,
    is_journey_completed = FALSE
WHERE i.current_stage = 6
  AND i.partner_id IS NULL
  AND EXISTS (
      SELECT 1
      FROM physical_contract_uploads p
      WHERE p.investment_id = i.id
  );

UPDATE investment_journeys j
SET current_stage = 5,
    is_completed = FALSE,
    updated_at = CURRENT_TIMESTAMP
FROM investments i
WHERE j.investment_id = i.id
  AND j.current_stage = 6
  AND i.partner_id IS NULL
  AND EXISTS (
      SELECT 1
      FROM physical_contract_uploads p
      WHERE p.investment_id = i.id
  );
