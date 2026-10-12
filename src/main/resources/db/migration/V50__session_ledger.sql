-- V50 — Sổ buổi học (docs/VONG_DOI_HOC_VIEN_PLAN.md L2, §3.5, §3.7 luật 1–2).
--
-- Số buổi còn lại của học viên chỉ giảm khi quét cổng; trung tâm không dùng cổng (giáo viên điểm danh) thì số buổi
-- không bao giờ giảm. Sổ này là nguồn duy nhất của số dư: mọi nguồn điểm danh (quét cổng, giáo viên, lễ tân) đi qua một
-- hàm, mỗi (học viên, buổi) tiêu tối đa một buổi, và mọi thay đổi để lại một bút toán — không sửa số dư trực tiếp.
--
-- moov_pass_keys.remaining_sessions giữ lại làm BẢN SAO của tổng bút toán theo thẻ (để app hiển thị và cổng kiểm nhanh),
-- cập nhật cùng transaction với bút toán. Bất biến: remaining_sessions = SUM(quantity) của thẻ đó.
--
-- entry_type: PURCHASE (+) thu tiền / nạp buổi; CONSUME (−) có mặt / đi muộn; CONSUME_REVERSAL (+) sửa điểm danh về
-- không tiêu; ABSENCE_CHARGED (−) vắng không phép nếu chính sách tính buổi; FORFEIT (−) mất buổi (hết hạn / nghỉ);
-- ADJUST (±) chỉnh tay có lý do; TRANSFER_OUT / TRANSFER_IN chuyển lớp (dùng ở các đợt sau).
CREATE TABLE session_ledger (
    id                SERIAL PRIMARY KEY,
    student_id        INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_id          INTEGER      NOT NULL REFERENCES classes(id)  ON DELETE CASCADE,
    moov_pass_key_id  INTEGER      REFERENCES moov_pass_keys(id) ON DELETE SET NULL,
    entry_type        VARCHAR(24)  NOT NULL,
    quantity          INTEGER      NOT NULL,
    class_schedule_id INTEGER      REFERENCES class_schedules(id) ON DELETE SET NULL,
    attendance_id     INTEGER,
    ref_type          VARCHAR(32),
    ref_id            INTEGER,
    reason            VARCHAR(500),
    actor_user_id     INTEGER,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_session_ledger_type CHECK (entry_type IN
        ('PURCHASE', 'CONSUME', 'CONSUME_REVERSAL', 'ABSENCE_CHARGED', 'FORFEIT', 'ADJUST', 'TRANSFER_OUT', 'TRANSFER_IN')),
    CONSTRAINT ck_session_ledger_qty CHECK (quantity <> 0)
);
CREATE INDEX idx_session_ledger_enrollment ON session_ledger(student_id, class_id, created_at);
CREATE INDEX idx_session_ledger_key        ON session_ledger(moov_pass_key_id) WHERE moov_pass_key_id IS NOT NULL;
CREATE INDEX idx_session_ledger_schedule   ON session_ledger(class_schedule_id, student_id) WHERE class_schedule_id IS NOT NULL;

-- Số dư hiện có của các thẻ theo buổi đã gắn học viên + lớp: một bút toán mua = số buổi đã bán, và một bút toán chỉnh
-- (ADJUST) cho phần đã dùng, để SUM theo thẻ khớp remaining_sessions ngay sau migration.
INSERT INTO session_ledger (student_id, class_id, moov_pass_key_id, entry_type, quantity, ref_type, ref_id, reason, created_at)
SELECT k.student_id, k.class_id, k.id, 'PURCHASE', k.total_sessions, 'LEGACY_KEY', k.id, 'Opening balance (migration V50)',
       COALESCE(k.generated_at, CURRENT_TIMESTAMP)
FROM moov_pass_keys k
WHERE k.pass_type = 3 AND k.student_id IS NOT NULL AND k.class_id IS NOT NULL AND k.total_sessions > 0
  AND EXISTS (SELECT 1 FROM students s WHERE s.id = k.student_id)
  AND EXISTS (SELECT 1 FROM classes c WHERE c.id = k.class_id);

INSERT INTO session_ledger (student_id, class_id, moov_pass_key_id, entry_type, quantity, ref_type, ref_id, reason)
SELECT k.student_id, k.class_id, k.id, 'ADJUST', k.remaining_sessions - k.total_sessions, 'LEGACY_KEY', k.id,
       'Sessions already used before the ledger existed (migration V50)'
FROM moov_pass_keys k
WHERE k.pass_type = 3 AND k.student_id IS NOT NULL AND k.class_id IS NOT NULL AND k.total_sessions > 0
  AND k.remaining_sessions <> k.total_sessions
  AND EXISTS (SELECT 1 FROM students s WHERE s.id = k.student_id)
  AND EXISTS (SELECT 1 FROM classes c WHERE c.id = k.class_id);
