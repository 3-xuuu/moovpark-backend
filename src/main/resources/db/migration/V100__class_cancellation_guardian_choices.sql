-- Expand only: no invented consent or reversal of completed V99 settlements.
CREATE TABLE class_cancellation_choices (
 id SERIAL PRIMARY KEY,
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 student_id INTEGER NOT NULL REFERENCES students(id),
 class_id INTEGER NOT NULL REFERENCES classes(id),
 choice VARCHAR(8) NOT NULL CHECK(choice IN ('TRANSFER','REFUND')),
 destination_class_id INTEGER REFERENCES classes(id),
 quote_hash VARCHAR(64) NOT NULL CHECK(length(quote_hash)=64),
 sessions INTEGER NOT NULL CHECK(sessions>=0),
 amount NUMERIC(18,2) NOT NULL CHECK(amount>=0),
 currency_code VARCHAR(3),
 guardian_user_id INTEGER NOT NULL REFERENCES users(id),
 chosen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 exit_id INTEGER UNIQUE REFERENCES enrollment_exits(id),
 transfer_id INTEGER UNIQUE REFERENCES enrollment_transfers(id),
 resolved_at TIMESTAMP,
 UNIQUE(student_id,class_id),
 CHECK((choice='TRANSFER' AND destination_class_id IS NOT NULL AND destination_class_id<>class_id)
    OR (choice='REFUND' AND destination_class_id IS NULL)),
 CHECK((resolved_at IS NULL AND exit_id IS NULL AND transfer_id IS NULL)
    OR (resolved_at IS NOT NULL AND choice='TRANSFER' AND transfer_id IS NOT NULL AND exit_id IS NULL)
    OR (resolved_at IS NOT NULL AND choice='REFUND' AND exit_id IS NOT NULL AND transfer_id IS NULL)),
 CHECK(amount=0 OR currency_code IS NOT NULL)
);
CREATE INDEX idx_cancellation_choice_root ON class_cancellation_choices(root_tenant_id,class_id);
ALTER TABLE enrollment_exits ADD COLUMN cancellation_choice_id INTEGER UNIQUE REFERENCES class_cancellation_choices(id);
ALTER TABLE enrollment_transfers ADD COLUMN cancellation_choice_id INTEGER UNIQUE REFERENCES class_cancellation_choices(id);

CREATE FUNCTION guard_cancellation_choice() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE source classes%ROWTYPE;
BEGIN
 IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Guardian cancellation consent cannot be deleted'; END IF;
 IF TG_OP='UPDATE' THEN
  IF (to_jsonb(NEW)-'resolved_at'-'exit_id'-'transfer_id') IS DISTINCT FROM
     (to_jsonb(OLD)-'resolved_at'-'exit_id'-'transfer_id') OR OLD.resolved_at IS NOT NULL AND NEW IS DISTINCT FROM OLD THEN
   RAISE EXCEPTION 'Guardian cancellation consent and completed settlements are immutable';
  END IF;
 ELSE
  SELECT * INTO source FROM classes WHERE id=NEW.class_id FOR UPDATE;
  IF source.cancellation_started_at IS NULL OR source.closed_at IS NOT NULL
   OR NOT EXISTS(SELECT 1 FROM student_classes WHERE student_id=NEW.student_id AND class_id=NEW.class_id AND status IN ('ACTIVE','FROZEN'))
   OR NOT EXISTS(SELECT 1 FROM students WHERE id=NEW.student_id AND root_tenant_id=NEW.root_tenant_id)
   OR NOT EXISTS(SELECT 1 FROM partners WHERE id=source.partner_id AND COALESCE(parent_id,id)=NEW.root_tenant_id)
   OR NOT EXISTS(SELECT 1 FROM user_roles WHERE user_id=NEW.guardian_user_id AND roles='PARENT') THEN
   RAISE EXCEPTION 'Cancellation consent requires a live enrollment, matching tenant and guardian account';
  END IF;
 END IF;
 IF NEW.transfer_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM enrollment_transfers WHERE id=NEW.transfer_id AND cancellation_choice_id=NEW.id) THEN
  RAISE EXCEPTION 'Cancellation transfer must belong to this consent';
 END IF;
 IF NEW.exit_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM enrollment_exits WHERE id=NEW.exit_id AND cancellation_choice_id=NEW.id) THEN
  RAISE EXCEPTION 'Cancellation refund must belong to this consent';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancellation_choice BEFORE INSERT OR UPDATE OR DELETE ON class_cancellation_choices
 FOR EACH ROW EXECUTE FUNCTION guard_cancellation_choice();

CREATE FUNCTION guard_cancellation_exit() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE consent class_cancellation_choices%ROWTYPE; started TIMESTAMP;
BEGIN
 IF TG_OP='UPDATE' AND NEW.cancellation_choice_id IS DISTINCT FROM OLD.cancellation_choice_id THEN
  RAISE EXCEPTION 'Cancellation settlement linkage is immutable';
 END IF;
 IF NEW.cancellation_choice_id IS NULL THEN
  IF TG_OP='INSERT' THEN SELECT cancellation_started_at INTO started FROM classes WHERE id=NEW.class_id FOR UPDATE; END IF;
  IF TG_OP='INSERT' AND (NEW.exit_type='CENTER_CANCELLED' OR started IS NOT NULL) THEN
   RAISE EXCEPTION 'Guardian refund consent is required; automatic credit is disabled';
  END IF;
  RETURN NEW;
 END IF;
 SELECT * INTO consent FROM class_cancellation_choices WHERE id=NEW.cancellation_choice_id;
 IF TG_OP='UPDATE' AND consent.resolved_at IS NOT NULL AND NEW IS DISTINCT FROM OLD THEN
  RAISE EXCEPTION 'Completed cancellation settlement is immutable';
 END IF;
 IF consent.id IS NULL OR consent.choice<>'REFUND' OR consent.student_id<>NEW.student_id OR consent.class_id<>NEW.class_id
  OR NEW.exit_type<>'CENTER_CANCELLED' OR NEW.outcome<>'REFUNDED_OUTSIDE'
  OR NEW.amount_returned<>consent.amount OR NEW.external_ref IS NULL OR length(trim(NEW.external_ref))=0 OR NEW.actor_user_id IS NULL THEN
  RAISE EXCEPTION 'Cancellation refund must match guardian consent and outside refund evidence';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancellation_exit BEFORE INSERT OR UPDATE ON enrollment_exits
 FOR EACH ROW EXECUTE FUNCTION guard_cancellation_exit();

CREATE FUNCTION guard_cancellation_transfer() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE consent class_cancellation_choices%ROWTYPE;
BEGIN
 IF TG_OP='UPDATE' AND NEW.cancellation_choice_id IS DISTINCT FROM OLD.cancellation_choice_id THEN
  RAISE EXCEPTION 'Cancellation settlement linkage is immutable';
 END IF;
 IF NEW.cancellation_choice_id IS NULL THEN
  IF TG_OP='INSERT' AND EXISTS(SELECT 1 FROM classes WHERE id=NEW.from_class_id AND cancellation_started_at IS NOT NULL) THEN
   RAISE EXCEPTION 'Guardian transfer consent is required';
  END IF;
  RETURN NEW;
 END IF;
 SELECT * INTO consent FROM class_cancellation_choices WHERE id=NEW.cancellation_choice_id;
 IF TG_OP='UPDATE' AND consent.resolved_at IS NOT NULL AND NEW IS DISTINCT FROM OLD THEN
  RAISE EXCEPTION 'Completed cancellation settlement is immutable';
 END IF;
 IF consent.id IS NULL OR consent.choice<>'TRANSFER' OR consent.student_id<>NEW.student_id OR consent.class_id<>NEW.from_class_id
  OR consent.destination_class_id<>NEW.to_class_id OR consent.root_tenant_id<>NEW.root_tenant_id
  OR consent.quote_hash<>NEW.quote_hash OR consent.sessions<>NEW.sessions OR consent.amount<>NEW.source_value
  OR consent.currency_code IS DISTINCT FROM NEW.currency_code OR NEW.difference<>0 OR NEW.invoice_id IS NOT NULL
  OR NOT EXISTS(SELECT 1 FROM classes a JOIN classes b ON b.id=NEW.to_class_id JOIN partners p ON p.id=b.partner_id
    WHERE a.id=NEW.from_class_id AND a.course_id=b.course_id AND b.closed_at IS NULL AND b.cancellation_started_at IS NULL
    AND COALESCE(p.parent_id,p.id)=NEW.root_tenant_id) THEN
  RAISE EXCEPTION 'Cancellation transfer must preserve sessions and value within an equivalent course';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancellation_transfer BEFORE INSERT OR UPDATE ON enrollment_transfers
 FOR EACH ROW EXECUTE FUNCTION guard_cancellation_transfer();

-- Mixed-version writers cannot withdraw/delete a live student without the consent-linked settlement.
CREATE FUNCTION guard_cancellation_departure() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.status NOT IN ('ACTIVE','FROZEN') THEN
  IF TG_OP='DELETE' THEN RETURN OLD; ELSE RETURN NEW; END IF;
 END IF;
 IF TG_OP='UPDATE' AND NEW.class_id=OLD.class_id AND NEW.student_id=OLD.student_id AND NEW.status=OLD.status THEN RETURN NEW; END IF;
 IF EXISTS(SELECT 1 FROM classes WHERE id=OLD.class_id AND cancellation_started_at IS NOT NULL)
  AND NOT EXISTS(SELECT 1 FROM class_cancellation_choices c
   WHERE c.class_id=OLD.class_id AND c.student_id=OLD.student_id AND (
    EXISTS(SELECT 1 FROM enrollment_exits e WHERE e.cancellation_choice_id=c.id)
    OR EXISTS(SELECT 1 FROM enrollment_transfers t WHERE t.cancellation_choice_id=c.id))) THEN
  RAISE EXCEPTION 'Live cancellation enrollment requires a consent-linked settlement before departure';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; ELSE RETURN NEW; END IF;
END $$;
CREATE TRIGGER trg_cancellation_departure BEFORE UPDATE OR DELETE ON student_classes
 FOR EACH ROW EXECUTE FUNCTION guard_cancellation_departure();

CREATE FUNCTION guard_cancellation_unresolved_choices() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.cancellation_started_at IS NOT NULL AND NEW.closed_at IS NOT NULL AND
  EXISTS(SELECT 1 FROM class_cancellation_choices WHERE class_id=NEW.id AND resolved_at IS NULL) THEN
  RAISE EXCEPTION 'Class cancellation cannot close with unresolved guardian choices';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_cancellation_unresolved_choices BEFORE UPDATE ON classes
 FOR EACH ROW EXECUTE FUNCTION guard_cancellation_unresolved_choices();
