-- Add an explicit in-progress phase; do not infer cancellation from older closed classes.
ALTER TABLE classes ADD COLUMN cancellation_started_at TIMESTAMP,
 ADD COLUMN cancellation_reason VARCHAR(500),
 ADD COLUMN cancellation_actor_user_id INTEGER REFERENCES users(id);
ALTER TABLE classes ADD CONSTRAINT ck_class_cancellation_metadata CHECK (
 (cancellation_started_at IS NULL AND cancellation_reason IS NULL AND cancellation_actor_user_id IS NULL)
 OR (cancellation_started_at IS NOT NULL AND cancellation_reason IS NOT NULL
  AND length(trim(cancellation_reason))>0 AND cancellation_actor_user_id IS NOT NULL));

CREATE FUNCTION guard_class_cancellation_lifecycle() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='DELETE' THEN
  IF OLD.cancellation_started_at IS NOT NULL THEN RAISE EXCEPTION 'Cancellation history cannot be deleted'; END IF;
  RETURN OLD;
 END IF;
 IF OLD.cancellation_started_at IS NOT NULL AND (
   NEW.cancellation_started_at IS DISTINCT FROM OLD.cancellation_started_at
   OR NEW.cancellation_reason IS DISTINCT FROM OLD.cancellation_reason
   OR NEW.cancellation_actor_user_id IS DISTINCT FROM OLD.cancellation_actor_user_id
   OR (OLD.closed_at IS NOT NULL AND NEW.closed_at IS NULL)) THEN
  RAISE EXCEPTION 'Cancellation metadata is immutable and a cancelled class cannot reopen';
 END IF;
 IF NEW.cancellation_started_at IS NOT NULL AND NEW.closed_at IS NOT NULL AND (
  EXISTS(SELECT 1 FROM student_classes WHERE class_id=NEW.id AND status IN ('ACTIVE','FROZEN'))
  OR EXISTS(SELECT 1 FROM registration_requests WHERE class_id=NEW.id AND status IN ('PENDING','PAID','WAITLISTED'))) THEN
  RAISE EXCEPTION 'Class cancellation cannot close while enrollments or open orders remain';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_class_cancellation_lifecycle BEFORE UPDATE OR DELETE ON classes
 FOR EACH ROW EXECUTE FUNCTION guard_class_cancellation_lifecycle();

CREATE FUNCTION guard_cancelling_class_enrollment() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE started TIMESTAMP;
BEGIN
 IF TG_OP='UPDATE' AND NEW.completion_result IS NOT NULL AND NEW.completion_result IS DISTINCT FROM OLD.completion_result THEN
  SELECT cancellation_started_at INTO started FROM classes WHERE id=NEW.class_id FOR UPDATE;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class must settle enrollment through cancellation, not academic completion'; END IF;
 END IF;
 IF NEW.status IN ('ACTIVE','FROZEN') THEN
  IF TG_OP='UPDATE' AND NEW.class_id=OLD.class_id AND NEW.student_id=OLD.student_id AND NEW.status=OLD.status THEN RETURN NEW; END IF;
  SELECT cancellation_started_at INTO started FROM classes WHERE id=NEW.class_id FOR UPDATE;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class cannot accept new or reactivated enrollments'; END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancelling_class_enrollment BEFORE INSERT OR UPDATE ON student_classes
 FOR EACH ROW EXECUTE FUNCTION guard_cancelling_class_enrollment();

CREATE FUNCTION guard_cancelling_class_registration() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE started TIMESTAMP;
BEGIN
 IF NEW.status IN ('PENDING','PAID','WAITLISTED','CONFIRMED') THEN
  SELECT cancellation_started_at INTO started FROM classes WHERE id=NEW.class_id FOR UPDATE;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class cannot accept registrations, confirmations or seat offers'; END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancelling_class_registration BEFORE INSERT OR UPDATE ON registration_requests
 FOR EACH ROW EXECUTE FUNCTION guard_cancelling_class_registration();

CREATE FUNCTION guard_cancelling_class_schedule() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE started TIMESTAMP;
BEGIN
 IF NEW.status IS DISTINCT FROM 'CANCELLED' THEN
  IF TG_OP='UPDATE' AND NEW.class_id=OLD.class_id AND OLD.status IS DISTINCT FROM 'CANCELLED'
   AND NEW.date IS NOT DISTINCT FROM OLD.date AND NEW.start_time IS NOT DISTINCT FROM OLD.start_time
   AND NEW.end_time IS NOT DISTINCT FROM OLD.end_time THEN RETURN NEW; END IF;
  SELECT cancellation_started_at INTO started FROM classes WHERE id=NEW.class_id FOR UPDATE;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class cannot receive new or rescheduled sessions'; END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancelling_class_schedule BEFORE INSERT OR UPDATE ON class_schedules
 FOR EACH ROW EXECUTE FUNCTION guard_cancelling_class_schedule();

CREATE FUNCTION guard_cancelling_class_trial() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE started TIMESTAMP;
BEGIN
 IF NEW.status='BOOKED' THEN
  IF TG_OP='UPDATE' AND OLD.status='BOOKED' AND NEW.class_schedule_id=OLD.class_schedule_id THEN RETURN NEW; END IF;
  SELECT c.cancellation_started_at INTO started FROM classes c JOIN class_schedules s ON s.class_id=c.id
   WHERE s.id=NEW.class_schedule_id FOR UPDATE OF c;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class cannot receive new trial bookings'; END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancelling_class_trial BEFORE INSERT OR UPDATE ON trial_bookings
 FOR EACH ROW EXECUTE FUNCTION guard_cancelling_class_trial();

CREATE FUNCTION guard_cancelling_class_makeup() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE started TIMESTAMP;
BEGIN
 IF NEW.status='BOOKED' THEN
  IF TG_OP='UPDATE' AND OLD.status='BOOKED' AND NEW.booked_schedule_id=OLD.booked_schedule_id THEN RETURN NEW; END IF;
  SELECT c.cancellation_started_at INTO started FROM classes c JOIN class_schedules s ON s.class_id=c.id
   WHERE s.id=NEW.booked_schedule_id FOR UPDATE OF c;
  IF started IS NOT NULL THEN RAISE EXCEPTION 'A cancelling class cannot receive new makeup bookings'; END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancelling_class_makeup BEFORE INSERT OR UPDATE ON makeup_rights
 FOR EACH ROW EXECUTE FUNCTION guard_cancelling_class_makeup();
