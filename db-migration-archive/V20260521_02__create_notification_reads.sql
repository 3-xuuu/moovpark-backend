-- ============================================================================
-- V20260521_02: Per-user notification read tracking.
--
-- WHY tách bảng riêng (KHÔNG thêm cột is_read vào notifications):
--   Notification = broadcast — 1 row đại diện cho 1 nhóm (partnerId + type +
--   optional courseId/classId). Mọi user trong nhóm cùng nhìn 1 record. Nếu
--   thêm cột boolean trên notifications, user A đọc → user B cũng "thấy" đã
--   đọc → sai per-user semantics. Bảng phụ (notification_id, user_id) là
--   pattern chuẩn cho per-user read state trên broadcast notifications.
--
-- WHY composite PK (notification_id, user_id) thay vì surrogate id column:
--   Chỉ cần biết "user X đã đọc notification Y" — không có business meaning
--   nào khác cho row. Composite PK auto-prevent duplicate read entries +
--   index built-in cho 2 query phổ biến nhất (mark-read, count-unread).
--
-- WHY read_at TIMESTAMP NOT NULL:
--   Sự tồn tại của row = đã đọc; không tồn tại = chưa đọc. read_at chỉ phục
--   vụ audit / "đã đọc lúc nào". NOT NULL với DEFAULT NOW() đơn giản hoá
--   INSERT path (chỉ cần insert cặp ID).
--
-- WHY ON DELETE CASCADE cho cả 2 FK:
--   Xoá notification → đương nhiên xoá history đọc của nó.
--   Xoá user → không giữ lại read row đơn lẻ. Không có audit value để giữ.
-- ============================================================================

CREATE TABLE IF NOT EXISTS notification_reads (
    notification_id INTEGER NOT NULL,
    user_id         INTEGER NOT NULL,
    read_at         TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (notification_id, user_id),
    CONSTRAINT fk_notification_reads_notification
        FOREIGN KEY (notification_id) REFERENCES notifications(id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_reads_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- WHY index riêng theo user_id:
--   PK (notification_id, user_id) hỗ trợ tốt cho lookup theo notification_id
--   prefix. Nhưng query unread-count chạy theo user_id (LEFT JOIN từ
--   notifications WHERE nr.user_id = ?) → cần index theo user_id để
--   nested-loop hiệu quả.
CREATE INDEX IF NOT EXISTS ix_notification_reads_user
    ON notification_reads(user_id);
