-- Per-user read marker cho group chat lớp. 1-1 vẫn dùng messages.is_read;
-- group không có receiver_id riêng nên track theo (user, room) + mốc thời gian:
-- unread = số tin trong room có sent_at > last_read_at và sender != user.
CREATE TABLE chat_room_reads (
    id           SERIAL PRIMARY KEY,
    user_id      INT NOT NULL,
    room_name    VARCHAR(64) NOT NULL,
    last_read_at TIMESTAMP NOT NULL,
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP,
    CONSTRAINT uq_chat_room_reads UNIQUE (user_id, room_name)
);

CREATE INDEX idx_chat_room_reads_user ON chat_room_reads (user_id);
