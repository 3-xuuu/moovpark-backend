-- Group chat: messages can belong to a class-scoped room (room_name = 'class_<classId>')
-- instead of a 1-1 pair. For group messages receiver_id is NULL (no single receiver);
-- for legacy 1-1 messages room_name stays NULL (history still resolved by sender/receiver).
ALTER TABLE messages ADD COLUMN room_name VARCHAR(64);

-- Group history query filters by room_name; index keeps it cheap.
CREATE INDEX idx_messages_room_name ON messages (room_name);
