-- Sale activity log (school-web Phase 5). Mỗi cuộc gọi / tin Zalo / buổi gặp /
-- ghi chú tư vấn mà SALES thực hiện trên một lead.
--
-- WHY: trước đây `lead_stage_events` là nguồn duy nhất cho KPI `activityCount`.
-- Event đó chỉ sinh khi lead ĐỔI stage, nên nó đo "số lần kéo thẻ", không đo
-- công sức chăm sóc. Một lead được gọi 5 lần mà vẫn đứng ở CONSULTED đóng góp 0.
--
-- Bảng này cũng thay `lead_stage_events` làm nguồn tính response-time: mốc thật
-- là lần CHẠM đầu tiên tới phụ huynh (occurred_at), không phải lúc ai đó nhớ ra
-- phải kéo thẻ sang CONTACTED.
--
-- PostgreSQL.

CREATE TABLE IF NOT EXISTS lead_activities (
    id               SERIAL PRIMARY KEY,
    lead_id          INTEGER     NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    -- Staff thực hiện. NULL = sự kiện hệ thống.
    actor_staff_id   INTEGER,
    -- LeadActivityType (CALL / ZALO / EMAIL / MEETING / NOTE).
    type             VARCHAR(30) NOT NULL,
    -- CallOutcome (ANSWERED / NO_ANSWER / BUSY / CALLBACK_LATER / WRONG_NUMBER).
    -- Chỉ có nghĩa với CALL và MEETING.
    outcome          VARCHAR(30),
    content          TEXT,
    duration_seconds INTEGER,
    -- Thời điểm việc thực sự xảy ra (cho phép ghi bù). Khác created_at = lúc ghi.
    occurred_at      TIMESTAMP   NOT NULL,
    created_at       TIMESTAMP
);

-- Dòng thời gian của một lead.
CREATE INDEX IF NOT EXISTS idx_lead_activity_lead ON lead_activities (lead_id, occurred_at DESC);
-- Roll-up KPI theo staff.
CREATE INDEX IF NOT EXISTS idx_lead_activity_actor ON lead_activities (actor_staff_id, occurred_at);

-- ── Lịch nhắc liên hệ lại ───────────────────────────────────────────────────
-- WHY: lead nguội vì không ai nhớ hẹn gọi lại. Hai cột này biến phễu tĩnh thành
-- danh sách việc-cần-làm hằng ngày ("Hôm nay cần liên hệ").
ALTER TABLE leads ADD COLUMN IF NOT EXISTS next_follow_up_at TIMESTAMP;
-- Denormalize: lần chăm sóc gần nhất. Suy được từ lead_activities nhưng phải
-- quét cả bảng cho mỗi thẻ kanban — lưu sẵn để danh sách lead rẻ.
ALTER TABLE leads ADD COLUMN IF NOT EXISTS last_activity_at TIMESTAMP;

-- Truy vấn "lead đến hạn liên hệ" quét theo cột này.
CREATE INDEX IF NOT EXISTS idx_lead_follow_up ON leads (next_follow_up_at)
    WHERE next_follow_up_at IS NOT NULL;
