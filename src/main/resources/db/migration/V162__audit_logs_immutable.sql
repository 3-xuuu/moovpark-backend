-- TC-M-25: audit_logs is evidence, not editable data. Application code only inserts,
-- but a direct SQL UPDATE/DELETE used to succeed. Reject both at the database level so
-- a compromised or mistaken maintainer cannot rewrite a row without dropping the
-- trigger itself (which is a separate, auditable DDL change).
CREATE OR REPLACE FUNCTION audit_logs_reject_mutation()
RETURNS trigger AS $$
BEGIN
    -- A future retention job may delete expired rows, but only after explicitly
    -- opting in for its own transaction. Normal application SQL and ad-hoc UPDATEs
    -- (including rewrites of actor/path/status) stay impossible.
    IF TG_OP = 'DELETE' AND current_setting('app.audit_retention', true) = 'on' THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'audit_logs is append-only (attempted %)', TG_OP
        USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS audit_logs_append_only ON audit_logs;
CREATE TRIGGER audit_logs_append_only
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_reject_mutation();
