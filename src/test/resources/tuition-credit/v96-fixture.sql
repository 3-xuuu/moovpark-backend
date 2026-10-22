CREATE SCHEMA legacy_credit_v96_fixture;
SET search_path TO legacy_credit_v96_fixture;
CREATE TABLE users(id INTEGER PRIMARY KEY);
CREATE TABLE students(id INTEGER PRIMARY KEY,root_tenant_id INTEGER);
CREATE TABLE point_topups(id INTEGER PRIMARY KEY,root_partner_id INTEGER,wallet_id INTEGER,channel TEXT,status TEXT,
 bonus_points INTEGER,paid_points INTEGER,amount NUMERIC(18,2),currency_code TEXT);
CREATE TABLE enrollment_exits(id INTEGER PRIMARY KEY,point_topup_id INTEGER,student_id INTEGER,outcome TEXT,amount_returned NUMERIC(18,2));
CREATE TABLE point_ledger(id INTEGER PRIMARY KEY,wallet_id INTEGER,entry_type TEXT,ref_id INTEGER,paid_delta INTEGER,bonus_delta INTEGER,actor_user_id INTEGER);
CREATE TABLE revenue_ledger(id INTEGER PRIMARY KEY,source_type TEXT,source_ref_id INTEGER,reverses_entry_id INTEGER,
 gross_amount NUMERIC(18,2),complex_net NUMERIC(18,2),zone_net NUMERIC(18,2),complex_id INTEGER,zone_id INTEGER,custodian_node_id INTEGER,
 CONSTRAINT revenue_ledger_source_type_check CHECK(source_type IN ('POINT_TOPUP','ENROLLMENT_REFUND')));
CREATE TABLE tuition_credit_ledger(id INTEGER PRIMARY KEY,exit_id INTEGER,source_revenue_id INTEGER,student_id INTEGER,
 root_tenant_id INTEGER,entry_type TEXT,amount NUMERIC(18,2),currency_code TEXT,custodian_node_id INTEGER,actor_user_id INTEGER);
INSERT INTO users VALUES(99);
INSERT INTO students VALUES(5,1),(6,2);
INSERT INTO point_topups VALUES(10,1,20,'CREDIT','PAID',0,100,10.01,'USD');
INSERT INTO enrollment_exits VALUES(30,10,5,'WALLET_CREDIT',10.01);
INSERT INTO revenue_ledger VALUES(40,'POINT_TOPUP',10,NULL,10.01,10.01,0,1,NULL,1);
