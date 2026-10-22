CREATE SCHEMA cancellation_v100_fixture;
SET search_path TO cancellation_v100_fixture;
CREATE TABLE users(id INTEGER PRIMARY KEY);
CREATE TABLE classes(id INTEGER PRIMARY KEY,closed_at TIMESTAMP);
CREATE TABLE student_classes(student_id INTEGER,class_id INTEGER,status TEXT,PRIMARY KEY(student_id,class_id));
ALTER TABLE student_classes ADD COLUMN completion_result TEXT;
CREATE TABLE registration_requests(id INTEGER PRIMARY KEY,class_id INTEGER,status TEXT,waitlist_offer_expires_at TIMESTAMP);
CREATE TABLE class_schedules(id INTEGER PRIMARY KEY,class_id INTEGER,status TEXT,date DATE,start_time TIME,end_time TIME);
CREATE TABLE trial_bookings(id INTEGER PRIMARY KEY,class_schedule_id INTEGER,status TEXT);
CREATE TABLE makeup_rights(id INTEGER PRIMARY KEY,booked_schedule_id INTEGER,status TEXT);
INSERT INTO users VALUES(1),(2);
INSERT INTO classes VALUES(1,NULL),(2,NULL),(3,CURRENT_TIMESTAMP);
INSERT INTO student_classes(student_id,class_id,status) VALUES(5,1,'ACTIVE'),(6,1,'FROZEN'),(7,1,'WITHDRAWN'),(9,3,'ACTIVE');
INSERT INTO registration_requests VALUES(10,1,'PENDING',NULL),(11,1,'PAID',NULL),(12,1,'WAITLISTED',NULL);
INSERT INTO class_schedules VALUES(100,1,'SCHEDULED',CURRENT_DATE+1,'10:00','11:00'),
 (101,1,'SCHEDULED',CURRENT_DATE-1,'10:00','11:00'),(102,1,'CANCELLED',CURRENT_DATE+2,'10:00','11:00');

ALTER TABLE classes ADD COLUMN partner_id INTEGER DEFAULT 1, ADD COLUMN course_id INTEGER DEFAULT 7;
CREATE TABLE partners(id INTEGER PRIMARY KEY,parent_id INTEGER);
INSERT INTO partners VALUES(1,NULL),(2,NULL),(3,1);
CREATE TABLE students(id INTEGER PRIMARY KEY,root_tenant_id INTEGER);
INSERT INTO students VALUES(5,1),(6,1),(7,1),(9,1),(10,2);
CREATE TABLE user_roles(user_id INTEGER,roles TEXT);
INSERT INTO user_roles VALUES(1,'PARENT'),(2,'CENTER');
CREATE TABLE enrollment_exits(id SERIAL PRIMARY KEY,student_id INTEGER,class_id INTEGER,exit_type TEXT,outcome TEXT,
 amount_returned NUMERIC(18,2),external_ref TEXT,actor_user_id INTEGER);
CREATE TABLE enrollment_transfers(id SERIAL PRIMARY KEY,student_id INTEGER,from_class_id INTEGER,to_class_id INTEGER,
 root_tenant_id INTEGER,quote_hash VARCHAR(64),sessions INTEGER,source_value NUMERIC(18,2),currency_code TEXT,
 difference NUMERIC(18,2),invoice_id INTEGER);
INSERT INTO enrollment_exits VALUES(90,9,3,'CENTER_CANCELLED','TUITION_CREDIT',50,NULL,2);
