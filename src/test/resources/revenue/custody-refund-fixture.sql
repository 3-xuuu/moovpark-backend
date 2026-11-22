CREATE TEMP TABLE revenue_ledger (
 id SERIAL PRIMARY KEY,complex_id INTEGER,zone_id INTEGER,custodian_node_id INTEGER,occurred_at TIMESTAMP,
 source_type TEXT,source_ref_id INTEGER,gross_amount NUMERIC(18,2),zone_net NUMERIC(18,2),complex_net NUMERIC(18,2),
 cash_movement_amount NUMERIC(18,2),currency_code VARCHAR(3)
) ON COMMIT DROP;
CREATE TEMP TABLE enrollment_exits(id INTEGER PRIMARY KEY,outcome TEXT) ON COMMIT DROP;
INSERT INTO enrollment_exits VALUES(1,'REFUNDED_OUTSIDE'),(2,'REFUNDED_OUTSIDE'),(3,'REFUNDED_OUTSIDE'),
 (4,'REFUNDED_OUTSIDE'),(5,'TUITION_CREDIT'),(6,'WALLET_CREDIT'),(7,NULL);
INSERT INTO revenue_ledger(complex_id,zone_id,custodian_node_id,occurred_at,source_type,source_ref_id,gross_amount,zone_net,complex_net) VALUES
 (1,2,1,'2026-09-01 12:00:00','REGISTRATION_FEE',100,1000,1000,0),
 (1,2,1,'2026-09-20 12:00:00','ENROLLMENT_REFUND',1,-400,-400,0),
 (1,2,1,'2026-09-21 12:00:00','ENROLLMENT_REFUND',5,-200,-200,0),
 (1,2,1,'2026-09-22 12:00:00','ENROLLMENT_REFUND',6,-50,-50,0),
 (1,2,1,'2026-09-23 12:00:00','ENROLLMENT_REFUND',70,-30,-30,0),
 (1,2,1,'2026-09-23 12:00:00','ENROLLMENT_REFUND',7,-30,-30,0),
 (1,2,1,'2026-09-24 12:00:00','REGISTRATION_REVERSAL',1,-100,-100,0),
 (1,2,1,'2026-09-24 12:00:00','EVENT_TICKET_REVERSAL',1,-100,-100,0),
 (1,2,NULL,'2026-09-01 12:00:00','REGISTRATION_FEE',101,70,70,0),
 (1,2,NULL,'2026-09-25 12:00:00','ENROLLMENT_REFUND',2,-20,-20,0),
 (1,3,1,'2026-09-01 12:00:00','REGISTRATION_FEE',102,300,300,0),
 (1,3,1,'2026-09-20 12:00:00','ENROLLMENT_REFUND',4,-100,-100,0),
 (9,8,9,'2026-09-01 12:00:00','REGISTRATION_FEE',103,999,999,0),
 (9,8,9,'2026-09-20 12:00:00','ENROLLMENT_REFUND',3,-500,-500,0),
 (1,NULL,1,'2026-09-01 12:00:00','MOOVPASS_STANDALONE',104,200,0,200),
 (1,2,1,'2026-10-01 00:00:00','ENROLLMENT_REFUND',1,-900,-900,0);
-- C12: credit-capable sources carry explicit cash evidence; the plain receipts and verified outside refunds here moved their gross.
UPDATE revenue_ledger SET cash_movement_amount = gross_amount WHERE source_type IN ('REGISTRATION_FEE','ENROLLMENT_REFUND');
