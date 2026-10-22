UPDATE classes SET cancellation_started_at=CURRENT_TIMESTAMP,cancellation_reason='Center cancelled',cancellation_actor_user_id=2 WHERE id=1;
-- Historic completed credit remains intact, never invented as parent consent.
DO $$ BEGIN
 IF (SELECT amount_returned FROM enrollment_exits WHERE id=90)<>50 OR EXISTS(SELECT 1 FROM class_cancellation_choices) THEN
  RAISE EXCEPTION 'Legacy history was changed';
 END IF;
END $$;
CREATE FUNCTION must_reject(command TEXT) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
 BEGIN EXECUTE command;
 EXCEPTION WHEN OTHERS THEN RETURN;
 END;
 RAISE EXCEPTION 'Unexpectedly accepted: %',command;
END $$;
SELECT must_reject($q$INSERT INTO enrollment_exits(student_id,class_id,exit_type,outcome,amount_returned,actor_user_id)
 VALUES(5,1,'CENTER_CANCELLED','TUITION_CREDIT',100,2)$q$);
SELECT must_reject($q$UPDATE student_classes SET status='WITHDRAWN' WHERE student_id=5 AND class_id=1$q$);
SELECT must_reject($q$DELETE FROM student_classes WHERE student_id=6 AND class_id=1$q$);
SELECT must_reject($q$INSERT INTO enrollment_transfers(student_id,from_class_id,to_class_id) VALUES(5,1,2)$q$);
SELECT must_reject($q$INSERT INTO class_cancellation_choices(root_tenant_id,student_id,class_id,choice,quote_hash,sessions,amount,guardian_user_id)
 VALUES(2,5,1,'REFUND',repeat('a',64),6,100,1)$q$);
SELECT must_reject($q$INSERT INTO class_cancellation_choices(root_tenant_id,student_id,class_id,choice,quote_hash,sessions,amount,currency_code,guardian_user_id)
 VALUES(1,5,1,'REFUND',repeat('a',64),6,100,'USD',2)$q$);
INSERT INTO class_cancellation_choices(id,root_tenant_id,student_id,class_id,choice,quote_hash,sessions,amount,currency_code,guardian_user_id)
 VALUES(10,1,5,1,'REFUND',repeat('a',64),6,100,'USD',1);
SELECT must_reject($q$UPDATE class_cancellation_choices SET amount=99 WHERE id=10$q$);
SELECT must_reject($q$DELETE FROM class_cancellation_choices WHERE id=10$q$);
SELECT must_reject($q$UPDATE class_cancellation_choices SET exit_id=90,resolved_at=CURRENT_TIMESTAMP WHERE id=10$q$);
SELECT must_reject($q$INSERT INTO enrollment_exits(student_id,class_id,exit_type,outcome,amount_returned,actor_user_id,cancellation_choice_id)
 VALUES(5,1,'CENTER_CANCELLED','REFUNDED_OUTSIDE',100,2,10)$q$);
SELECT must_reject($q$INSERT INTO enrollment_exits(student_id,class_id,exit_type,outcome,amount_returned,external_ref,actor_user_id,cancellation_choice_id)
 VALUES(5,1,'CENTER_CANCELLED','REFUNDED_OUTSIDE',99,'receipt',2,10)$q$);
INSERT INTO enrollment_exits(id,student_id,class_id,exit_type,outcome,amount_returned,external_ref,actor_user_id,cancellation_choice_id)
 VALUES(91,5,1,'CENTER_CANCELLED','REFUNDED_OUTSIDE',100,'receipt',2,10);
SELECT must_reject($q$INSERT INTO enrollment_exits(student_id,class_id,exit_type,outcome,amount_returned,external_ref,actor_user_id,cancellation_choice_id)
 VALUES(5,1,'CENTER_CANCELLED','REFUNDED_OUTSIDE',100,'receipt duplicate',2,10)$q$);
UPDATE student_classes SET status='WITHDRAWN' WHERE student_id=5 AND class_id=1;
UPDATE class_cancellation_choices SET exit_id=91,resolved_at=CURRENT_TIMESTAMP WHERE id=10;
SELECT must_reject($q$UPDATE class_cancellation_choices SET resolved_at=NULL,exit_id=NULL WHERE id=10$q$);
SELECT must_reject($q$UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1$q$);
INSERT INTO class_cancellation_choices(id,root_tenant_id,student_id,class_id,choice,destination_class_id,quote_hash,sessions,amount,currency_code,guardian_user_id)
 VALUES(11,1,6,1,'TRANSFER',2,repeat('b',64),8,80,'USD',1);
SELECT must_reject($q$INSERT INTO enrollment_transfers(student_id,from_class_id,to_class_id,root_tenant_id,quote_hash,sessions,source_value,currency_code,difference,cancellation_choice_id)
 VALUES(6,1,2,1,repeat('b',64),8,80,'USD',10,11)$q$);
UPDATE classes SET course_id=8 WHERE id=2;
SELECT must_reject($q$INSERT INTO enrollment_transfers(student_id,from_class_id,to_class_id,root_tenant_id,quote_hash,sessions,source_value,currency_code,difference,cancellation_choice_id)
 VALUES(6,1,2,1,repeat('b',64),8,80,'USD',0,11)$q$);
UPDATE classes SET course_id=7 WHERE id=2;
INSERT INTO enrollment_transfers(id,student_id,from_class_id,to_class_id,root_tenant_id,quote_hash,sessions,source_value,currency_code,difference,cancellation_choice_id)
 VALUES(92,6,1,2,1,repeat('b',64),8,80,'USD',0,11);
UPDATE student_classes SET status='WITHDRAWN' WHERE student_id=6 AND class_id=1;
INSERT INTO student_classes(student_id,class_id,status) VALUES(6,2,'ACTIVE');
UPDATE registration_requests SET status='CANCELLED' WHERE class_id=1;
SELECT must_reject($q$UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1$q$);
UPDATE class_cancellation_choices SET transfer_id=92,resolved_at=CURRENT_TIMESTAMP WHERE id=11;
UPDATE classes SET closed_at=CURRENT_TIMESTAMP WHERE id=1;
SELECT must_reject($q$UPDATE enrollment_exits SET cancellation_choice_id=NULL WHERE id=91$q$);
SELECT must_reject($q$UPDATE enrollment_exits SET external_ref='changed receipt' WHERE id=91$q$);
SELECT must_reject($q$UPDATE enrollment_transfers SET difference=1 WHERE id=92$q$);
DO $$ BEGIN
 IF (SELECT COUNT(*) FROM class_cancellation_choices WHERE resolved_at IS NOT NULL)<>2
  OR (SELECT closed_at FROM classes WHERE id=1) IS NULL THEN RAISE EXCEPTION 'Class obligations remain unsettled'; END IF;
END $$;
