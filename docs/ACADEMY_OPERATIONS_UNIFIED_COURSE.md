# Academy vận hành hợp nhất

Course chính: `moovpark-operations-academy`.

Course này chỉ hợp nhất hai course root CENTER và COMPLEX. Course PARTNER chi nhánh vẫn giữ nguyên, không nhập vào course này và không bị archive. Cây nội dung root được trả về cho role CENTER/COMPLEX; từng lesson được mở hoặc khóa ở server theo role và `planName`. Lesson bị khóa không trả body, video, attachment hay đường dẫn thực hành, đồng thời không thể đọc quiz hoặc ghi tiến độ qua API.

## Cấu trúc rút gọn

Course gồm 18 bài nội dung và 7 quiz, tổng cộng 25 lesson (trước khi gom là 57). Các bài thao tác cùng một luồng được ghép lại; quiz chỉ đặt tại những mốc kiểm tra chính và mỗi quiz còn 6 câu được lấy đều từ bộ câu hỏi nguồn.

- CENTER/root chung: 12 bài nội dung.
- Trong đó 2 bài Hyper (`MoovPass`, `Inbox/Banner/Moov AI`) khóa với Center Pro.
- COMPLEX: thêm 6 bài nội dung chuyên biệt.
- PARTNER: không nằm trong course này.

Nếu course 57 lesson đã được seed và đã có người học, cần kiểm tra/migrate progress trước khi re-seed vì các slug atomic cũ sẽ được thay bằng slug bài đã gom.

## Ma trận quyền

| Policy | Người được học |
|---|---|
| `ROOT_COMMON` | CENTER Pro, CENTER Hyper Licensing và COMPLEX |
| `CENTER_ROOT` | CENTER Pro và CENTER Hyper Licensing |
| `CENTER_HYPER` | CENTER có plan `HYPER_LICENSE`/`ENTERPRISE` |
| `COMPLEX_ROOT` | root COMPLEX |
| `HYPER_ROOT` | root COMPLEX hoặc CENTER Hyper Licensing |

## Các phần bị khóa có chủ đích

- CENTER Pro: khóa MoovPass, lỗi quét cổng, Inbox public request, Banner/Moov AI và quiz của các chương trộn những tính năng này.
- CENTER Hyper Licensing: mở toàn bộ phần chung và các lesson `HYPER_ROOT`; phần đặc thù zone/map của COMPLEX vẫn khóa.
- COMPLEX: mở phần chung, toàn bộ phần COMPLEX và các lesson `HYPER_ROOT`.
- PARTNER: tiếp tục học course `moovpark-partner-branch-operations` như hiện tại.

## Apply database

1. Chạy migration `V20260828_02__academy_lesson_access_policy.sql`.
2. Chạy `scripts/postgresql/seed_academy_operations_courses_quizzes.sql`.
3. Chỉ khi các course cũ chưa có enrollment, chạy `scripts/postgresql/archive_academy_legacy_operations_courses.sql`.

Script archive chỉ xét hai course CENTER/COMPLEX và tự rollback nếu phát hiện enrollment cũ. Không đụng course hoặc tiến độ PARTNER. Nếu production đã có người học root, cần lập migration ánh xạ tiến độ riêng trước khi unpublish hai course legacy.

## Regenerate và kiểm tra

```bash
node scripts/academy/audit-content.mjs operations
node scripts/academy/emit-seed.mjs operations
```

Nguồn hợp nhất nằm ở `scripts/academy/content/operations.mjs`; file này chỉ tái sử dụng nội dung từ `center.source24.mjs` và `complex.mjs`. Partner không được import.

## Sai lệch sản phẩm cần xử lý riêng

- Plan seed `V20260718_01__seed_membership_plans.sql` đang bật `allow_moovpass=true` cho Professional, trong khi menu/tài liệu mô tả MoovPass là Hyper. Cần chốt business rule rồi sửa seed hoặc tài liệu; Academy hiện bám theo menu runtime và khóa ở `HYPER_ROOT`.
- Tài liệu video Center nói Pro không có toàn bộ Inbox, trong khi menu runtime vẫn cho CENTER vào consultations và chỉ gate một số nguồn/request. Policy Academy khóa lesson Inbox tổng hợp cho Pro theo hướng an toàn.
