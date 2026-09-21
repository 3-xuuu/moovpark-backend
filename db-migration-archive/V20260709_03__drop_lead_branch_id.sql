-- `leads.branch_id` was never written: create() only ever set partner_id, so the
-- column stayed NULL while partner_id already identified the owning node (root
-- tenant or one of its branches). Two columns answering the same question is a
-- second source of truth waiting to drift.
--
-- Model (option A): leads.partner_id = the node that OWNS the lead.
--   - Lead created at the root  → partner_id = root id
--   - Lead created at a branch  → partner_id = branch id
-- Roll-up for the root stays free: the repository queries already match
-- `partner_id = :id OR partner_id IN (children of :id)`.
--
-- This differs on purpose from notifications/report templates, where branch_id
-- exists because the asset is owned by the ROOT and merely scoped to a branch.
-- A lead is operational data owned by the branch itself.

ALTER TABLE leads DROP COLUMN IF EXISTS branch_id;
