-- Follow V102 fixture/assertions inside its scratch schema.
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
ALTER TABLE classes ADD COLUMN partner_id INTEGER DEFAULT 1;
INSERT INTO classes(id,partner_id) VALUES(3,3);
INSERT INTO enrollment_exits VALUES(3,'TUITION_CREDIT');
INSERT INTO revenue_ledger VALUES(4,'ENROLLMENT_REFUND');
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,exit_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(14,1,1,3,4,2,'VND','EXIT_CREDIT',2000000);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
