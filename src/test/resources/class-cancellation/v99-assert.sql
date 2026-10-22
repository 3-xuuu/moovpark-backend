UPDATE classes SET cancellation_started_at=CURRENT_TIMESTAMP,cancellation_reason='Not enough students',cancellation_actor_user_id=1 WHERE id=1;
DO $$
DECLARE rejected BOOLEAN; scenario INTEGER;
BEGIN
 IF (SELECT closed_at FROM classes WHERE id=1) IS NOT NULL THEN RAISE EXCEPTION 'Cancellation closed too early'; END IF;
 IF (SELECT cancellation_started_at FROM classes WHERE id=3) IS NOT NULL THEN RAISE EXCEPTION 'Legacy closed class was inferred to be cancelled'; END IF;
 FOR scenario IN 1..15 LOOP
  rejected:=false;
  BEGIN
   CASE scenario
    WHEN 1 THEN UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1;
    WHEN 2 THEN INSERT INTO student_classes(student_id,class_id,status) VALUES(8,1,'ACTIVE');
    WHEN 3 THEN UPDATE student_classes SET status='ACTIVE' WHERE student_id=7 AND class_id=1;
    WHEN 4 THEN UPDATE student_classes SET status='ACTIVE' WHERE student_id=6 AND class_id=1;
    WHEN 5 THEN INSERT INTO registration_requests(id,class_id,status) VALUES(13,1,'PENDING');
    WHEN 6 THEN UPDATE registration_requests SET waitlist_offer_expires_at=CURRENT_TIMESTAMP+INTERVAL '1 day' WHERE id=12;
    WHEN 7 THEN UPDATE registration_requests SET status='CONFIRMED' WHERE id=11;
    WHEN 8 THEN INSERT INTO class_schedules(id,class_id,status,date) VALUES(103,1,'SCHEDULED',CURRENT_DATE+3);
    WHEN 9 THEN UPDATE class_schedules SET status='SCHEDULED' WHERE id=102;
    WHEN 10 THEN UPDATE class_schedules SET date=CURRENT_DATE+4 WHERE id=101;
    WHEN 11 THEN UPDATE classes SET cancellation_actor_user_id=2 WHERE id=1;
    WHEN 12 THEN DELETE FROM classes WHERE id=1;
    WHEN 13 THEN INSERT INTO trial_bookings VALUES(1,101,'BOOKED');
    WHEN 14 THEN INSERT INTO makeup_rights VALUES(1,101,'BOOKED');
    WHEN 15 THEN UPDATE student_classes SET status='WITHDRAWN',completion_result='COMPLETED' WHERE student_id=5 AND class_id=1;
   END CASE;
  EXCEPTION WHEN raise_exception THEN rejected:=true;
  END;
  IF NOT rejected THEN RAISE EXCEPTION 'Invalid lifecycle scenario % accepted',scenario; END IF;
 END LOOP;
END $$;

UPDATE class_schedules SET status='CANCELLED' WHERE id=100;
UPDATE student_classes SET status='WITHDRAWN' WHERE class_id=1;
DO $$
DECLARE rejected BOOLEAN:=false;
BEGIN
 BEGIN
  UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'Open orders failed to block finalization'; END IF;
END $$;
UPDATE registration_requests SET status='CANCELLED' WHERE class_id=1;
UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1;
DO $$
DECLARE rejected BOOLEAN:=false;
BEGIN
 IF (SELECT closed_at FROM classes WHERE id=1) IS NULL THEN RAISE EXCEPTION 'Settled class did not close'; END IF;
 BEGIN
  UPDATE classes SET closed_at=NULL WHERE id=1;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'Cancelled class reopened'; END IF;
 IF (SELECT status FROM class_schedules WHERE id=101)<>'SCHEDULED' THEN RAISE EXCEPTION 'Past session changed'; END IF;
END $$;

-- Ordinary open/closed classes retain their old behavior.
INSERT INTO student_classes(student_id,class_id,status) VALUES(8,2,'ACTIVE');
INSERT INTO registration_requests(id,class_id,status) VALUES(14,2,'PENDING');
INSERT INTO class_schedules(id,class_id,status,date) VALUES(104,2,'SCHEDULED',CURRENT_DATE+3);
UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=2;
UPDATE classes SET closed_at=NULL WHERE id=2;
