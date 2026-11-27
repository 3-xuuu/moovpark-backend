-- Lịch sử học thử gắn vào học viên: lead chuyển thành học viên thì các lượt học thử của lead được gắn student_id
-- (docs/testing/UAT_UI_FIX_PLAN.md B5). Nullable: lượt học thử của lead chưa chuyển vẫn chỉ có lead_id.
ALTER TABLE trial_bookings ADD COLUMN student_id INTEGER REFERENCES students(id) ON DELETE SET NULL;
CREATE INDEX idx_trial_bookings_student ON trial_bookings(student_id) WHERE student_id IS NOT NULL;

-- Bù cho lead đã chuyển trước khi có cột này (bỏ lượt đã huỷ).
UPDATE trial_bookings tb
   SET student_id = l.converted_student_id
  FROM leads l
 WHERE l.id = tb.lead_id
   AND l.converted_student_id IS NOT NULL
   AND tb.status <> 'CANCELLED'
   AND EXISTS (SELECT 1 FROM students s WHERE s.id = l.converted_student_id);
