CREATE SCHEMA tuition_installment_v121_fixture;
SET search_path TO tuition_installment_v121_fixture;
CREATE TABLE users(id INTEGER PRIMARY KEY);
CREATE TABLE tuition_charges(
 id INTEGER PRIMARY KEY,registration_request_id INTEGER NOT NULL,partner_id INTEGER NOT NULL,
 student_id INTEGER NOT NULL,total_amount NUMERIC(18,2) NOT NULL,currency_code VARCHAR(3) NOT NULL,
 status VARCHAR(20) NOT NULL
);
CREATE TABLE invoices(
 id INTEGER PRIMARY KEY,registration_request_id INTEGER,partner_id INTEGER,amount NUMERIC(18,2),
 currency_code VARCHAR(3),status VARCHAR(20),payment_method VARCHAR(20),payment_reference VARCHAR(200),
 custodian_node_id INTEGER,confirmed_by INTEGER
);
INSERT INTO users VALUES(9);
INSERT INTO tuition_charges VALUES(1,10,3,7,100000,'VND','DUE'),(2,20,4,8,100,'USD','DUE'),(3,30,3,7,100000,'VND','PAID');
INSERT INTO invoices VALUES
 (11,10,3,30000,'VND','CONFIRMED','CASH',NULL,3,9),
 (12,10,3,70000,'VND','CONFIRMED','BANK_TRANSFER','BANK-12',3,9),
 (13,10,3,80000,'VND','CONFIRMED','CASH',NULL,3,9),
 (14,20,4,10,'USD','CONFIRMED','CASH',NULL,4,9),
 (15,10,3,10,'USD','CONFIRMED','CASH',NULL,3,9),
 (16,10,3,10,'VND','PENDING','CASH',NULL,3,9),
 (17,30,3,70000,'VND','CONFIRMED','CASH',NULL,3,9);

