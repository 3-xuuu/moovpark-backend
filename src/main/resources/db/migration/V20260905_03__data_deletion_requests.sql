-- "Right to be Forgotten" — PRD Compliance (trang 13): phụ huynh yêu cầu xoá
-- dữ liệu cá nhân/hình ảnh của con em. Privacy policy hiện tại ĐÃ HỨA quyền
-- này ("Yêu cầu xóa tài khoản của bạn") nhưng chưa hề có luồng thật — chỉ có
-- thể liên hệ email/hotline thủ công. Bảng này là hạ tầng cho luồng tự phục vụ.
--
-- WHY chỉ target STUDENT (không phải toàn bộ tài khoản Parent)?
-- -> Phạm vi PRD nói rõ "xoá dữ liệu cá nhân/hình ảnh của CON EM". Xoá toàn bộ
--    tài khoản Parent là việc khác hẳn (Parent có thể còn con khác đang học,
--    và xoá tài khoản đụng tới đăng nhập/thanh toán) — không mở rộng phạm vi
--    khi chưa được yêu cầu.
--
-- WHY 3 trạng thái (không có APPROVED trung gian)?
-- -> Duyệt = thực thi ẩn danh hoá NGAY trong cùng transaction (xem
--    DataDeletionRequestServiceImpl.approve). Không có trạng thái "đã duyệt
--    nhưng chưa xoá" — tránh 1 request kẹt lơ lửng nếu quên bước thực thi.
create table data_deletion_requests (
    id                      serial primary key,
    student_id              integer not null references students(id),
    -- Denormalize root_tenant_id tại thời điểm tạo — CENTER lọc hàng đợi theo
    -- tenant mình mà không cần JOIN students mỗi lần list (cùng convention
    -- root_tenant_id đã denormalize trên students/reports/...).
    root_tenant_id          integer,
    requested_by_parent_id  integer not null references parents(id),
    reason                  text,
    status                  varchar(20) not null default 'PENDING',
    resolved_at             timestamp,
    resolved_by_user_id     integer,
    resolution_note         text,
    created_at              timestamp not null default now(),
    updated_at              timestamp
);

create index idx_data_deletion_requests_root_tenant on data_deletion_requests (root_tenant_id, status);
create index idx_data_deletion_requests_student on data_deletion_requests (student_id);

comment on table data_deletion_requests is
    'Yêu cầu xoá dữ liệu cá nhân học sinh theo "Right to be Forgotten" — xem DataDeletionRequestServiceImpl.';
comment on column data_deletion_requests.status is 'PENDING | COMPLETED | REJECTED';
