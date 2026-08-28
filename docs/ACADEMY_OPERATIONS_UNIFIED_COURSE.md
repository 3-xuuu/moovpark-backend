# Academy vận hành hợp nhất

Course chính: `moovpark-operations-academy`.

Course này thay cho ba course vận hành tách rời của CENTER, COMPLEX và PARTNER. Cây nội dung luôn được trả về đầy đủ cho người có một trong ba role; từng lesson được mở hoặc khóa ở server theo role, plan, loại root và quyền được ủy quyền. Lesson bị khóa không trả body, video, attachment hay đường dẫn thực hành, đồng thời không thể đọc quiz hoặc ghi tiến độ qua API.

## Ma trận quyền

| Policy | Người được học |
|---|---|
| `CENTER_ROOT` | CENTER Pro và CENTER Hyper Licensing |
| `CENTER_HYPER` | CENTER có plan `HYPER_LICENSE`/`ENTERPRISE` |
| `COMPLEX_ROOT` | root COMPLEX |
| `HYPER_ROOT` | root COMPLEX hoặc CENTER Hyper Licensing |
| `PARTNER` | PARTNER thuộc CENTER/COMPLEX |
| `PARTNER_HYPER_TREE` | PARTNER thuộc COMPLEX hoặc CENTER Hyper Licensing |

`required_capabilities` là danh sách CSV và áp dụng theo phép AND: PARTNER phải có đủ tất cả capability ghi trên lesson/quiz.

## Các phần bị khóa có chủ đích

- CENTER Pro: khóa MoovPass, lỗi quét cổng, Inbox public request, Banner/Moov AI và quiz của các chương trộn những tính năng này.
- CENTER Hyper Licensing: mở các lesson trên và các lesson quản trị tenant dùng chung với COMPLEX; phần đặc thù zone/map của COMPLEX vẫn khóa.
- COMPLEX: mở toàn bộ phần COMPLEX và các lesson `HYPER_ROOT`; phần Center/Partner không thuộc role vẫn khóa.
- PARTNER: mở nghiệp vụ chi nhánh cơ bản. Các lesson quản lý học viên, nhân sự, tuyển dụng, tài khoản ngân hàng, payroll, MoovPass, notifications, reports và certificates chỉ mở khi root đã giao đúng capability.

## Apply database

1. Chạy migration `V20260828_02__academy_lesson_access_policy.sql`.
2. Chạy `scripts/postgresql/seed_academy_operations_courses_quizzes.sql`.
3. Chỉ khi các course cũ chưa có enrollment, chạy `scripts/postgresql/archive_academy_legacy_operations_courses.sql`.

Script archive tự rollback nếu phát hiện enrollment cũ. Không xóa course hoặc tiến độ cũ. Nếu production đã có người học, cần lập migration ánh xạ tiến độ riêng trước khi unpublish ba course legacy.

## Regenerate và kiểm tra

```bash
node scripts/academy/audit-content.mjs operations
node scripts/academy/emit-seed.mjs operations
```

Nguồn hợp nhất nằm ở `scripts/academy/content/operations.mjs`; file này tái sử dụng nội dung chi tiết từ `center.source24.mjs`, `complex.mjs` và `partner.source24.mjs` rồi gắn policy, không sao chép nội dung thành một nguồn thứ tư.

## Sai lệch sản phẩm cần xử lý riêng

- Plan seed `V20260718_01__seed_membership_plans.sql` đang bật `allow_moovpass=true` cho Professional, trong khi menu/tài liệu mô tả MoovPass là Hyper. Cần chốt business rule rồi sửa seed hoặc tài liệu; Academy hiện bám theo menu runtime và khóa ở `CENTER_HYPER`.
- Tài liệu video Center nói Pro không có toàn bộ Inbox, trong khi menu runtime vẫn cho CENTER vào consultations và chỉ gate một số nguồn/request. Policy Academy khóa lesson Inbox tổng hợp cho Pro theo hướng an toàn.
- Seed Partner hiện dùng `moovpark-partner-branch-operations`; script drop/archive đã được sửa để nhận diện cả slug này lẫn slug cũ `moovpark-for-branch-manager`.
