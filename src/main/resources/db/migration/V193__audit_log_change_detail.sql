-- TC-A-14: sensitive changes (role, active flag, ...) need before/after values in the audit trail.
-- Stored as a small JSON object {"field":{"before":..,"after":..}}; NULL for plain request rows.
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS change_detail TEXT;
