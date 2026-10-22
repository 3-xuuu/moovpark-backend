CREATE SCHEMA c2_backfill_fixture;
SET search_path TO c2_backfill_fixture;
CREATE TABLE partners(id INTEGER PRIMARY KEY, parent_id INTEGER, country TEXT);
CREATE TABLE moov_pass_keys(id INTEGER PRIMARY KEY, partner_id INTEGER, issue_price NUMERIC(18,2));
CREATE TABLE session_ledger(id INTEGER PRIMARY KEY, student_id INTEGER, class_id INTEGER, moov_pass_key_id INTEGER,
 entry_type TEXT, quantity INTEGER, ref_type TEXT, ref_id INTEGER, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE revenue_ledger(id INTEGER PRIMARY KEY, source_type TEXT, note TEXT);
CREATE TABLE invoices(id INTEGER PRIMARY KEY, registration_request_id INTEGER, moov_pass_key_id INTEGER, status TEXT, amount NUMERIC(18,2));
CREATE TABLE tuition_charges(id INTEGER PRIMARY KEY, registration_request_id INTEGER, created_at TIMESTAMP, currency_code VARCHAR(3));
CREATE TABLE moov_pass_topup_requests(id INTEGER PRIMARY KEY, moov_pass_key_id INTEGER, status TEXT, total_amount NUMERIC(18,2), currency_code VARCHAR(3));
INSERT INTO partners VALUES (1,NULL,'VN'),(2,1,NULL),(3,NULL,'US');
INSERT INTO moov_pass_keys SELECT i,2,900 FROM generate_series(1,15) i;
INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id) VALUES
 (1,1,1,1,'PURCHASE',3,'REGISTRATION',100),
 (2,1,1,2,'PURCHASE',10,'REGISTRATION',200),
 (3,1,1,2,'PURCHASE',10,'REGISTRATION',200),
 (4,1,1,3,'PURCHASE',5,'TOPUP_STAFF_FREE',3),
 (5,1,1,4,'PURCHASE',2,'TOPUP_MANUAL',501),
 (6,1,1,5,'PURCHASE',2,'TOPUP_ONLINE',502),
 (7,1,1,6,'PURCHASE',3,'STANDALONE',6),
 (8,1,1,7,'PURCHASE',4,'TOPUP_STAFF_PAID',7),
 (9,1,1,8,'PURCHASE',4,'TOPUP_STAFF_PAID',8),
 (10,1,1,8,'PURCHASE',4,'TOPUP_STAFF_PAID',8),
 (11,1,1,9,'PURCHASE',10,'LEGACY_KEY',9),
 (12,1,1,10,'TRANSFER_IN',3,'TRANSFER',88),
 (13,1,1,11,'PURCHASE',4,'TOPUP_STAFF_PAID',11);
INSERT INTO invoices VALUES
 (1,100,NULL,'CONFIRMED',1000000),(2,200,NULL,'CONFIRMED',2000000),
 (3,NULL,7,'CONFIRMED',400000),(4,NULL,8,'CONFIRMED',800000),
 (5,NULL,11,'CONFIRMED',400000),(6,NULL,11,'CONFIRMED',900000);
INSERT INTO moov_pass_topup_requests VALUES (501,4,'PAID',50,'USD'), (502,5,'APPROVED',400,'USD');
INSERT INTO revenue_ledger VALUES (1,'REGISTRATION_FEE','original'),
 (2,'ENROLLMENT_REFUND','Enrollment exit #1 returned part of ledger #1. Reason: fixture'),
 (3,'ENROLLMENT_REFUND','Unmatched historical note');
