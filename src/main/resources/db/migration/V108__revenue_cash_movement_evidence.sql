-- NULL preserves unknown historical cash meaning. Writers populate verified new entries.
ALTER TABLE revenue_ledger ADD COLUMN cash_movement_amount NUMERIC(18,2);
