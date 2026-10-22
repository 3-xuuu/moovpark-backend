-- Run after transfers/v93-fixture.sql and V93, inside the same scratch schema.
CREATE TABLE enrollment_exits(id INTEGER PRIMARY KEY,outcome TEXT,
 CONSTRAINT ck_enrollment_exits_outcome CHECK(outcome IN ('NO_REFUND','WALLET_CREDIT','REFUNDED_OUTSIDE')));
CREATE TABLE tuition_charges(id INTEGER PRIMARY KEY);
INSERT INTO enrollment_exits VALUES(1,'WALLET_CREDIT'),(2,'NO_REFUND');
INSERT INTO tuition_charges VALUES(1),(2),(3),(4),(5),(6);
INSERT INTO students VALUES(2);
INSERT INTO partners VALUES(2);
