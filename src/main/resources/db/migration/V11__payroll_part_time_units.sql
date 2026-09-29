ALTER TABLE payroll_items ADD COLUMN IF NOT EXISTS pay_type VARCHAR(20);
ALTER TABLE payroll_items ADD COLUMN IF NOT EXISTS work_units NUMERIC(10, 2);

COMMENT ON COLUMN payroll_items.pay_type IS 'Snapshot cách trả lương của dòng BASE';
COMMENT ON COLUMN payroll_items.work_units IS 'Số giờ/ngày/tuần thực tế của BASE part-time';
