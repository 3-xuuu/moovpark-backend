-- TC-B-05: guardians can choose CREDIT and MAKEUP when the center cancels a class, but V100's table CHECKs
-- (shape + resolved) and guard_cancellation_exit only knew TRANSFER/REFUND, so those two choices failed with a 500.
-- V159 widened only the choice list. Drop every CHECK that mentions the choice column and recreate them for all four values.
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN SELECT conname FROM pg_constraint
             WHERE conrelid = 'class_cancellation_choices'::regclass AND contype = 'c'
               AND pg_get_constraintdef(oid) ~ 'choice'
    LOOP
        EXECUTE format('ALTER TABLE class_cancellation_choices DROP CONSTRAINT %I', c.conname);
    END LOOP;
END $$;

ALTER TABLE class_cancellation_choices ADD CONSTRAINT class_cancellation_choices_choice_check
    CHECK (choice IN ('TRANSFER','REFUND','CREDIT','MAKEUP'));
ALTER TABLE class_cancellation_choices ADD CONSTRAINT class_cancellation_choices_shape_check
    CHECK ((choice='TRANSFER' AND destination_class_id IS NOT NULL AND destination_class_id<>class_id)
        OR (choice IN ('REFUND','CREDIT','MAKEUP') AND destination_class_id IS NULL));
-- CREDIT resolves in the same transaction; a zero-value enrollment has nothing to credit so exit_id stays NULL.
-- MAKEUP only confirms the makeup rights granted at cancellation: no exit and no transfer.
ALTER TABLE class_cancellation_choices ADD CONSTRAINT class_cancellation_choices_resolved_check
    CHECK ((resolved_at IS NULL AND exit_id IS NULL AND transfer_id IS NULL)
        OR (resolved_at IS NOT NULL AND choice='TRANSFER' AND transfer_id IS NOT NULL AND exit_id IS NULL)
        OR (resolved_at IS NOT NULL AND choice='REFUND' AND exit_id IS NOT NULL AND transfer_id IS NULL)
        OR (resolved_at IS NOT NULL AND choice IN ('CREDIT','MAKEUP') AND transfer_id IS NULL
            AND (choice='CREDIT' OR exit_id IS NULL)));

CREATE OR REPLACE FUNCTION guard_cancellation_exit() RETURNS trigger LANGUAGE plpgsql AS $$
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
 IF consent.id IS NULL OR consent.student_id<>NEW.student_id OR consent.class_id<>NEW.class_id
  OR NEW.exit_type<>'CENTER_CANCELLED' OR NEW.amount_returned<>consent.amount OR NEW.actor_user_id IS NULL
  OR NOT ((consent.choice='REFUND' AND NEW.outcome='REFUNDED_OUTSIDE'
           AND NEW.external_ref IS NOT NULL AND length(trim(NEW.external_ref))>0)
       OR (consent.choice='CREDIT' AND NEW.outcome='TUITION_CREDIT')) THEN
  RAISE EXCEPTION 'Cancellation settlement must match guardian consent and its evidence';
 END IF;
 RETURN NEW;
END $$;
