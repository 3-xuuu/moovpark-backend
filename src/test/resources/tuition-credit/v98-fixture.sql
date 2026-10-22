CREATE SCHEMA allocation_v98_fixture;
SET search_path TO allocation_v98_fixture;
CREATE TABLE partners(id INTEGER PRIMARY KEY);
CREATE TABLE users(id INTEGER PRIMARY KEY);
CREATE TABLE point_wallets(id INTEGER PRIMARY KEY,root_partner_id INTEGER);
CREATE TABLE point_topups(id INTEGER PRIMARY KEY,wallet_id INTEGER,root_partner_id INTEGER,paid_points INTEGER);
CREATE TABLE point_ledger(id INTEGER PRIMARY KEY,wallet_id INTEGER,entry_type TEXT,paid_delta INTEGER,ref_id INTEGER);
INSERT INTO partners VALUES(1),(2);
INSERT INTO users VALUES(99),(100);
INSERT INTO point_wallets VALUES(20,1),(21,2);
INSERT INTO point_topups VALUES(10,20,1,100),(11,20,1,100),(12,21,2,100),(13,20,1,100);
INSERT INTO point_ledger VALUES(1,20,'TOPUP',100,10),(2,20,'TOPUP',100,11),
 (3,20,'REDEEM',-80,50),(4,20,'REFUND',-80,NULL),(5,21,'TOPUP',100,12),(6,20,'TOPUP',100,13);
