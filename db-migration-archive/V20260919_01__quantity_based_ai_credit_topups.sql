-- One-off AI credits are now priced linearly in 1,000-credit increments.
-- Keep legacy pack codes so already-paid or pending invoices remain fulfillable.
ALTER TABLE ai_credit_topup_grants
    DROP CONSTRAINT IF EXISTS ai_credit_topup_pack_check;

ALTER TABLE ai_credit_topup_grants
    ADD CONSTRAINT ai_credit_topup_purchase_code_check
    CHECK (
        pack_code IN ('AI_PACK_1K', 'AI_PACK_5K', 'AI_PACK_20K', 'AI_PACK_50K')
        OR pack_code ~ '^AI_CREDITS_[1-9][0-9]*$'
    );
