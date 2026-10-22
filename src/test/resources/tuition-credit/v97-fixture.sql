-- Apply after the V96 fixture, V96 migration and V96 assertions (which leave a full V96 receipt).
ALTER TABLE tuition_credit_ledger ADD COLUMN transfer_id INTEGER,ADD COLUMN charge_id INTEGER,ADD COLUMN credit_entry_id INTEGER;
ALTER TABLE tuition_credit_ledger ADD CONSTRAINT ck_tuition_credit_kind CHECK(entry_type IN ('EXIT_CREDIT','CHARGE_APPLICATION'));
CREATE UNIQUE INDEX uq_exit_credit_source ON tuition_credit_ledger(exit_id,source_revenue_id) WHERE exit_id IS NOT NULL;
INSERT INTO point_topups VALUES(11,1,20,'CREDIT','PAID',0,100,10.01,'USD');
INSERT INTO enrollment_exits VALUES(31,11,5,'WALLET_CREDIT',10.01);
INSERT INTO revenue_ledger VALUES(41,'POINT_TOPUP',11,NULL,10.01,10.01,0,1,NULL,1);
