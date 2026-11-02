-- V119: minimal tables the online tuition-credit hold migration depends on.
-- The migration itself is applied after this file, inside the same transaction.
CREATE SCHEMA tuition_hold_v119_fixture;
SET search_path TO tuition_hold_v119_fixture;
CREATE TABLE partners(id INTEGER PRIMARY KEY);
CREATE TABLE students(id INTEGER PRIMARY KEY,root_tenant_id INTEGER);
CREATE TABLE users(id INTEGER PRIMARY KEY);
CREATE TABLE tuition_charges(id INTEGER PRIMARY KEY,partner_id INTEGER,student_id INTEGER,total_amount NUMERIC(18,2),
 currency_code VARCHAR(3),status VARCHAR(20));
CREATE TABLE tuition_payment_intents(id BIGINT PRIMARY KEY,source_type VARCHAR(30),source_ref_id INTEGER,
 status VARCHAR(20),amount NUMERIC(18,2),currency_code VARCHAR(3),expires_at TIMESTAMP);
CREATE TABLE tuition_credit_ledger(id INTEGER PRIMARY KEY,root_tenant_id INTEGER,student_id INTEGER,
 currency_code VARCHAR(3),entry_type TEXT,credit_entry_id INTEGER,amount NUMERIC(18,2));
INSERT INTO partners VALUES(1),(2);
INSERT INTO students VALUES(3,1),(4,2);
INSERT INTO users VALUES(99);
-- Two charges of 100.01 USD for student 3, each with a 70.01 online remainder.
INSERT INTO tuition_charges VALUES(7,1,3,100.01,'USD','DUE'),(8,1,3,100.01,'USD','DUE');
INSERT INTO tuition_payment_intents VALUES
 (50,'TUITION_CHARGE',7,'PENDING',70.01,'USD','2026-11-01 10:30:00'),
 (51,'TUITION_CHARGE',8,'PENDING',70.01,'USD','2026-11-01 10:30:00'),
 (52,'TUITION_CHARGE',8,'PENDING',70.01,'USD','2026-11-01 10:30:00'),
 (53,'TUITION_CHARGE',7,'PENDING',71.01,'USD','2026-11-01 10:30:00'),
 (54,'TUITION_CHARGE',8,'PENDING',70.01,'USD','2026-11-01 10:30:00'),
 (55,'TUITION_CHARGE',8,'PENDING',70.01,'USD','2026-11-01 10:30:00');
-- Issuances: student 3 owns 40+50 USD, student 4 owns 100 USD in another root.
INSERT INTO tuition_credit_ledger VALUES(10,1,3,'USD','TRANSFER_CREDIT',NULL,40.00),
 (11,1,3,'USD','TRANSFER_CREDIT',NULL,50.00),(20,2,4,'USD','TRANSFER_CREDIT',NULL,100.00);
