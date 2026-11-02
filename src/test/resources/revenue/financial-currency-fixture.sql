CREATE TABLE tuition_charges(partner_id INTEGER, total_amount NUMERIC, currency_code TEXT, status TEXT, due_date DATE);
INSERT INTO tuition_charges VALUES
 (2,100,'VND','DUE','2026-01-01'),
 (2,50,'VND','DUE','2026-09-29'),
 (2,999,'USD','PAID','2026-01-01'),
 (2,999,NULL,'DRAFT','2026-01-01'),
 (2,999,'USD','CANCELLED','2026-01-01'),
 (2,999,'USD','DUE','2026-09-30'),
 (2,999,'USD','DUE','2026-10-01'),
 (2,999,'USD','DUE',NULL),
 (3,999,'USD','DUE','2026-01-01'),
 (4,0,NULL,'DUE','2026-09-01'),
 (4,-50,'USD','DUE','2026-08-01'),
 (4,50,'USD','DUE','2026-08-01'),
 (5,100,'USD','PAID','2026-01-01');
CREATE TABLE payroll_periods(id INTEGER PRIMARY KEY, partner_id INTEGER, status TEXT, period DATE);
CREATE TABLE payroll_items(period_id INTEGER, partner_id INTEGER, currency TEXT, amount NUMERIC);
INSERT INTO payroll_periods VALUES
 (1,1,'LOCKED','2026-08-02'), (2,1,'APPROVED','2026-09-30'),
 (3,1,'PAID','2026-09-01'), (4,1,'DRAFT','2026-09-01'),
 (5,1,'PAID','2026-08-01'), (6,1,'PAID','2026-10-01');
INSERT INTO payroll_items VALUES
 (1,2,'VND',100), (2,2,'VND',200), (3,2,'VND',50),
 (4,2,NULL,999), (5,2,'USD',999), (6,2,'USD',999),
 (2,3,'USD',999), (1,4,NULL,0), (2,4,'USD',-50), (3,4,'USD',50);
