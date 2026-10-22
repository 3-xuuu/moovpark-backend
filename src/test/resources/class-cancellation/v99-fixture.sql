CREATE SCHEMA cancellation_v99_fixture;
SET search_path TO cancellation_v99_fixture;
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
