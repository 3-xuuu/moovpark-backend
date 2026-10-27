-- C12: preserve the cash custody breakdown when a settlement period closes.
-- Historical periods stay NULL because gross revenue cannot prove past cash movement.
ALTER TABLE branch_settlement_periods
    ADD COLUMN collected_cash numeric(18,2),
    ADD COLUMN held_by_branch_cash numeric(18,2),
    ADD COLUMN unknown_custody_cash numeric(18,2);

-- Old periods have no cash snapshot. New periods must preserve the whole breakdown together.
ALTER TABLE branch_settlement_periods
    ADD CONSTRAINT ck_branch_settlement_cash_snapshot
    CHECK (
        (collected_cash IS NULL AND held_by_branch_cash IS NULL AND unknown_custody_cash IS NULL)
        OR (collected_cash IS NOT NULL AND held_by_branch_cash IS NOT NULL AND unknown_custody_cash IS NOT NULL
            AND collected_cash = held_by_branch_cash + held_by_root + unknown_custody_cash)
    );
