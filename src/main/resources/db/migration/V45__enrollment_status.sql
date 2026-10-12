-- V45 — Ghi danh có trạng thái + lịch sử (docs/VONG_DOI_HOC_VIEN_PLAN.md N1b, §3.4).
--
-- student_classes vừa là "học viên đang ở lớp nào" vừa là bảng ghi danh, nhưng chỉ có một cờ is_withdrawn: không biết
-- học viên vào lớp ngày nào, rút ngày nào, vì sao, theo đơn nào; rút rồi vào lại thì dấu vết cũ mất. Migration này:
--   1. thêm status + ngày + lý do + đơn nguồn ngay trên student_classes (khoá chính vẫn là (student_id, class_id) —
--      mỗi cặp một dòng, vào lại thì mở lại dòng đó);
--   2. giữ is_withdrawn nhưng thành cột TÍNH (generated) từ status. Hơn 40 truy vấn đọc is_withdrawn (đếm sĩ số, điểm
--      danh, khảo sát, chat lớp...) tiếp tục chạy nguyên; chỉ còn MỘT nơi ghi là status (EnrollmentService);
--   3. enrollment_events: nhật ký bất biến mỗi lần vào / rút / vào lại ("đã từng học lớp này, nghỉ ngày X vì Y").
--
-- Chỉ có hai trạng thái ACTIVE / WITHDRAWN vì chỉ hai trạng thái này có code: hoàn thành, bảo lưu, chuyển lớp thêm cùng
-- lúc có code xử lý chúng (các đợt L2 / L4 sẽ mở rộng CHECK và biểu thức cột tính).
ALTER TABLE student_classes
    ADD COLUMN status                  VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN start_date              DATE,
    ADD COLUMN end_date                DATE,
    ADD COLUMN status_changed_at       TIMESTAMP,
    ADD COLUMN status_reason           VARCHAR(500),
    ADD COLUMN registration_request_id INTEGER REFERENCES registration_requests(id) ON DELETE SET NULL;

-- is_withdrawn cũ cho phép NULL (và các truy vấn "= FALSE" bỏ sót dòng NULL); coi NULL là chưa rút.
UPDATE student_classes
SET status = CASE WHEN COALESCE(is_withdrawn, FALSE) THEN 'WITHDRAWN' ELSE 'ACTIVE' END,
    start_date = registration_date::date,
    end_date = CASE WHEN COALESCE(is_withdrawn, FALSE) THEN CURRENT_DATE ELSE NULL END,
    status_changed_at = COALESCE(registration_date, CURRENT_TIMESTAMP);

ALTER TABLE student_classes DROP COLUMN is_withdrawn;
ALTER TABLE student_classes
    ADD COLUMN is_withdrawn BOOLEAN GENERATED ALWAYS AS (status = 'WITHDRAWN') STORED;

ALTER TABLE student_classes
    ADD CONSTRAINT ck_student_classes_status CHECK (status IN ('ACTIVE', 'WITHDRAWN'));

CREATE INDEX idx_student_classes_student_status ON student_classes(student_id, status);

CREATE TABLE enrollment_events (
    id                      SERIAL PRIMARY KEY,
    student_id              INTEGER NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_id                INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    event_type              VARCHAR(24) NOT NULL,
    from_status             VARCHAR(16),
    to_status               VARCHAR(16) NOT NULL,
    reason                  VARCHAR(500),
    actor_user_id           INTEGER,
    registration_request_id INTEGER,
    created_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_enrollment_event_type CHECK (event_type IN ('ENROLLED', 'WITHDRAWN', 'RE_ENROLLED', 'RESTORED'))
);

CREATE INDEX idx_enrollment_events_student_class ON enrollment_events(student_id, class_id, created_at DESC);

-- Dòng lịch sử đầu tiên cho ghi danh đang có, để mọi cặp (học viên, lớp) có ít nhất một sự kiện.
INSERT INTO enrollment_events (student_id, class_id, event_type, from_status, to_status, created_at)
SELECT student_id, class_id, 'ENROLLED', NULL, 'ACTIVE', COALESCE(registration_date, CURRENT_TIMESTAMP)
FROM student_classes;
INSERT INTO enrollment_events (student_id, class_id, event_type, from_status, to_status, created_at)
SELECT student_id, class_id, 'WITHDRAWN', 'ACTIVE', 'WITHDRAWN', COALESCE(status_changed_at, CURRENT_TIMESTAMP)
FROM student_classes WHERE status = 'WITHDRAWN';
