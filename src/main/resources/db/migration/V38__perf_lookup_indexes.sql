-- Index cho các cột tra cứu nóng chưa có index (rà soát N+1 2026-10-06,
-- docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §4). Đối chiếu V0 (pg_dump prod 21/09/2026) + V1–V37:
-- messages không có index nào ngoài PK; user_roles, tenant_settings, các cột user_id/parent_id
-- là khoá ngoại nhưng Postgres không tự tạo index cho khoá ngoại.
--
-- WHY CONCURRENTLY: không khoá ghi bảng messages/students đang chạy prod.
-- WHY file chỉ có CREATE INDEX CONCURRENTLY: lệnh này không chạy được trong transaction;
--   Flyway (PostgreSQL) tự chạy migration ngoài transaction khi mọi lệnh đều thuộc loại này.
--   Không trộn lệnh khác vào file.
-- WHY IF NOT EXISTS: có thể chạy tay trước giờ deploy (bảng lớn tạo index lâu, Flyway chạy lúc
--   app boot → trượt healthcheck); migration sau đó sẽ bỏ qua index đã có.

-- Chat: tin cuối / đếm chưa đọc theo room, lịch sử room.
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_messages_room_sent ON messages (room_name, sent_at DESC) WHERE room_name IS NOT NULL;
-- Chat 1-1: badge chưa đọc, đếm chưa đọc theo người gửi, đánh dấu đã đọc.
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_messages_receiver_unread ON messages (receiver_id, sender_id) WHERE is_read = false;
-- Hội thoại 1-1, KPI phản hồi.
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_messages_sender_sent ON messages (sender_id, sent_at);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_messages_receiver_sent ON messages (receiver_id, sent_at);

-- Nạp roles của mỗi User (mỗi request đã đăng nhập).
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_user_roles_user ON user_roles (user_id);
-- TenantSettingRepository.findByPartnerId.
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_tenant_settings_partner ON tenant_settings (partner_id);

-- findByUserId: CallerContextService.resolve (mỗi request), ChatUserNameResolver (mỗi tin).
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_teachers_user ON teachers (user_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_parents_user ON parents (user_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_partners_user ON partners (user_id);
-- findByParentId / subquery "p.parentId = :partnerId" trong query phạm vi.
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_partners_parent ON partners (parent_id);

CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_students_parent ON students (parent_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_students_root_tenant ON students (root_tenant_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_assignment_submissions_assignment ON assignment_submissions (assignment_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_courses_program ON courses (program_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_class_schedules_partner_date ON class_schedules (partner_id, date);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_class_schedules_class ON class_schedules (class_id);
