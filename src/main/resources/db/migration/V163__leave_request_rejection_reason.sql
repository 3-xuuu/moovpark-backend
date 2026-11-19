-- TC-B-14: staff/teacher can reject a leave request with a reason. The parent app
-- showed no reason because the field did not exist; keep it on the request so the
-- decision is auditable after the fact.
ALTER TABLE leave_requests ADD COLUMN IF NOT EXISTS rejection_reason TEXT;
