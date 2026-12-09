# Audit MoovOS → Academy v2 (2026-12-09)

## 1. Kết luận ngắn

Academy v1 được viết ngày 22–24/09/2026. Từ đó đến 08/12/2026, riêng
`moovpark-web/src/libs/role-config.ts` có 56 commit thay đổi menu/quyền, chưa kể
`family-web`, `teacher-web`, `staff-web` và backend. Vì vậy nhiều module mới
không có bài học, một số câu chữ cũ không còn đúng.

Ba lỗi cấu trúc rõ nhất:

1. **OPERATIONS phát ra 18 lesson `ARTICLE`** trong khi `lesson-viewer-client.tsx`
   chỉ render player khi type là `VIDEO` hoặc `EMBED`. Dán `video_url` xong video
   vẫn không phát.
2. **Admin editor không đọc/ghi `access_policy` và `required_capabilities`**.
   Hai cột này đang quyết định quyền mở bài của OPERATIONS/PARTNER nhưng người
   soạn chỉ thấy được chúng trong seed SQL.
3. **Thiếu vai trò CASHIER** trong danh sách audience và không có khoá học nào,
   dù quầy điểm đã chạy thật.

Bản v2 sửa các lỗi trên, bổ sung module mới, thêm khoá CASHIER, xuất đủ 8 ngôn
ngữ và sinh danh sách video cần quay.

## 2. Bằng chứng module đã đổi sau Academy v1

Ngày viết nội dung v1: OPERATIONS 24/09, PARTNER 22/09, PARENT 22/09, TEACHER
22/09, các role nhân viên 24/09.

Các module mới/đổi sau mốc đó:

| Nhóm | Module mới hoặc thay đổi | Nguồn |
|---|---|---|
| Root | Rủi ro nghỉ học, mức hài lòng, tái ghi danh | `role-config.ts`, commit 10/2026 |
| Root | Ma trận đơn vị `/admin/overview` | `role-config.ts` |
| Root | Phân công giáo viên, ngày nghỉ | commit 10/11-2026 |
| Root | Doanh thu, đối soát nội bộ, quyền xác nhận tiền | commit 11/2026 |
| Root | Ví điểm, POS, quét cổng | commit 10-12/2026 |
| Root | Trials, audit log, translation review, add-on | commit 10-12/2026 |
| Staff | Vai trò CASHIER và quầy điểm | `role-config.ts` |
| Family | Ví điểm, biên lai, hoá đơn công ty, quà tặng | commit 15/10/2026 |
| Family | Growth profiles, reviews, privacy/data deletion | commit 10-11/2026 |
| Teacher | Coaching workspace, growth profile, point rewards | commit 01-05/10/2026 |
| Teacher | Reviews, settings/privacy | commit 10-11/2026 |
| Admin | Hộp thư, đăng ký, lớp, lịch, học viên, hoá đơn, payroll | hàng loạt commit UAT 10-12/2026 |

## 3. Lỗi và điểm khó hiểu trong cấu trúc cũ

### 3.1. Lesson OPERATIONS không thể phát video

`scripts/academy/content/operations.mjs` khai `lessonType: "ARTICLE"` cho toàn bộ
18 bài nội dung. Seed giữ nguyên type đó. `lesson-viewer-client.tsx` chỉ render
player khi:

```ts
if ((lesson.lessonType === "VIDEO" || lesson.lessonType === "EMBED") && embedUrl) {
```

Hệ quả: video OPERATIONS có dán URL cũng không hiện. Đây là lỗi im lặng vì seed
`ON CONFLICT` không sửa `video_url`, nhưng có sửa `lesson_type`.

**v2 sửa:** mọi lesson nội dung OPERATIONS được emit `VIDEO`.

### 3.2. Editor không thấy điều kiện mở bài

Backend trả `accessPolicy` và `requiredCapabilities`; seed OPERATIONS đang dùng
`WEBSITE_ROOT`, `COMPLEX_ROOT`, `HYPER_ROOT`, `ROOT_COMMON`. Nhưng
`course-builder-client.tsx` cũ không có hai field này. Người soạn không thể:

- biết bài nào bị khoá theo gói/quyền;
- sửa khi quyền sản phẩm thay đổi;
- phát hiện bài bị khoá nhầm.

**v2 sửa:** thêm select `Điều kiện mở bài`, chip chọn `Quyền được uỷ quyền`, đọc
và ghi đúng hai field.

### 3.3. Bài mới mặc định `ARTICLE`

Nút “Thêm bài học” tạo `lessonType: "ARTICLE"`. Với một LMS thao tác, mặc định
đúng phải là `VIDEO`; nếu không người soạn dán video URL và không hiểu vì sao
không phát.

**v2 sửa:** mặc định `VIDEO` ở cả `/admin/academy` và `/admin/academy-tenant`.

### 3.4. Bài thi cuối khoá bị ẩn khi đang sửa bài

`QuizEditor courseId` chỉ render khi chưa chọn bài. Người soạn đang sửa một bài
không thấy bài thi cuối khoá, dù backend lưu nó ở `academy_quizzes.course_id`.

**v2 sửa:** bài thi cuối khoá thành một card riêng, luôn hiện dưới editor.

### 3.5. Tạo/đổi tên chương dùng `window.prompt`

Không có validate, không dịch, dễ bấm nhầm và không xem lại được.

**v2 sửa:** modal có input, nút Lưu/Huỷ, trạng thái loading.

### 3.6. Thiếu CASHIER

`ACADEMY_AUDIENCE_ROLES` cũ thiếu `CASHIER`; không có course
`moovpark-for-cashier`. Trong khi CASHIER chỉ có hai màn thật: POS và tab ca thu.

**v2 sửa:** thêm role và khoá 2 bài.

### 3.7. Hai seed OPERATIONS cũ vẫn tồn tại

`seed_academy_center_courses_quizzes.sql` và
`seed_academy_complex_courses_quizzes.sql` vẫn sinh course legacy. Chúng chỉ nên
được archive, không chạy lại. Nếu deploy chạy cả 3 seed, catalog có thêm 2 khoá
cũ và người học thấy trùng.

**Khuyến nghị:** chỉ đưa `scripts/postgresql/academy-v2/*` vào deploy; giữ hai
seed cũ ngoài pipeline.

### 3.8. Pipeline dịch gây hiểu nhầm

`content/*.mjs` (trừ OPERATIONS) chứa 6 ngôn ngữ, trong đó `zh/th/id/ms` của
nhiều file là placeholder tiếng Việt. `emit-seed.mjs` mới overlay catalog
`translations/*.json` để ra 8 ngôn ngữ. Nghĩa là:

- đọc file content tưởng nội dung đã dịch, thực tế chưa;
- sửa tiếng Việt mà quên chạy translator là seed fail;
- catalog có thể stale.

**v2 xử lý:** `build-v2.mjs` áp catalog cũ một lần rồi ghi ra file content v2 đã
đủ 8 ngôn ngữ; `emit-seed` chạy với `ACADEMY_SKIP_TRANSLATIONS=1`. Đổi lại, khi
sửa nội dung v2 phải sửa trực tiếp cả 8 ngôn ngữ (hoặc chạy lại pipeline dịch).
Không còn trạng thái “file content một đằng, seed một nẻo”.

Riêng ba bài cũ có claim sai về MoovPass/Website đã được viết lại toàn bộ 8 ngôn
ngữ. Các bài cũ khác vẫn giữ bản dịch catalog cũ; cần người bản ngữ đọc lại trước
khi coi là bản cuối.

## 4. Cấu trúc Academy v2

Giữ mô hình **một khoá cho một nhóm người học**, vì `AcademyLessonAccessPolicy`
hiện chỉ khoá theo root type/gói/quyền, không có track theo role. Gộp tất cả vào
một khoá sẽ phải thêm bảng `academy_lesson_audience_roles`, là migration lớn hơn
nhiều so với lợi ích.

| Khoá | Chapter | Lesson nội dung | Quiz | Tổng lesson |
|---|---:|---:|---:|---:|
| OPERATIONS | 17 | 24 | 7 | 31 |
| PARTNER | 8 | 10 | 6 | 16 |
| PARENT | 9 | 9 | 7 | 16 |
| TEACHER | 9 | 9 | 7 | 16 |
| RECEPTION | 9 | 9 | 8 | 17 |
| ACADEMIC | 11 | 11 | 9 | 20 |
| SALES | 7 | 7 | 5 | 12 |
| ACCOUNTANT | 8 | 8 | 6 | 14 |
| HR | 5 | 5 | 5 | 10 |
| GATE_SCANNER | 2 | 2 | 2 | 4 |
| CASHIER | 2 | 2 | 0 | 2 |
| **Tổng** | **87** | **96** | **62** | **158** |

Điểm mới so với v1:

- OPERATIONS thêm 6 chapter: dashboard/cảnh báo sớm, vận hành học vụ cấp root,
  doanh thu/đối soát/quyền xác nhận, ví điểm/POS, sự kiện/quét cổng/trials,
  gói/add-on/quản trị dữ liệu.
- PARTNER thêm 2: quầy MoovPass/POS/trials; thông báo/ngôn ngữ/cấu hình.
- PARENT thêm 2: ví điểm/biên lai/growth profile; privacy/data deletion.
- TEACHER thêm 2: ví/điểm thưởng/coaching; settings/privacy/reviews.
- RECEPTION thêm 1: POS/trials/tra cứu lớp-lịch-học phí.
- ACADEMIC thêm 2: phân công giáo viên/ngày nghỉ; trials/churn/renewals.
- SALES thêm 2: tra cứu học viên/lớp/trials; payslip/giới hạn quyền.
- ACCOUNTANT thêm 2: doanh thu/đối soát; ví điểm/quyền xác nhận.
- CASHIER: khoá mới 2 bài.
- Tất cả khoá xuất đủ `vi,en,zh,th,id,ms,fr,es`.
- Ba bài cũ có claim sai về MoovPass/Website được viết lại toàn bộ 8 ngôn ngữ:
  `moovpass-and-gate-scans`, `payroll-and-plan`, `hyper-inbox-banner-and-ai`.
  MoovPass là tính năng gói (`allowMoovpass`), không đi kèm Website add-on.

## 5. Thay đổi trong mã nguồn

| File | Thay đổi |
|---|---|
| `scripts/academy/v2/build-v2.mjs` | Ghép nội dung cũ + chapter mới, sửa OPERATIONS sang VIDEO, xuất file 8 ngôn ngữ và manifest |
| `scripts/academy/v2/new-*.mjs` | Nội dung 8 ngôn ngữ cho 21 bài mới |
| `scripts/academy/v2/build-video-plan.mjs` | Sinh `docs/ACADEMY_V2_VIDEO_PLAN.md` |
| `scripts/academy/v2/build-new-video-scripts.mjs` | Sinh lời thoại 21 video mới |
| `scripts/academy/emit-seed.mjs` | Hỗ trợ `ACADEMY_CONTENT_DIR`, `ACADEMY_SEED_DIR`, `ACADEMY_SKIP_TRANSLATIONS`; sửa lỗi seed không có quiz |
| `services/academy.service.ts` | Thêm `CASHIER`, thêm `WEBSITE_ROOT` vào type |
| `academy-client.tsx` | Dùng nhãn role chung, có CASHIER |
| `course-builder-client.tsx` | Thêm access policy/capabilities, modal chương, badge thiếu video, bài thi cuối khoá luôn hiện, mặc định VIDEO |
| `academy-tenant/.../tenant-course-builder-client.tsx` | Mặc định VIDEO |
| `dictionaries/admin/*.ts` | Thêm nhãn builder cho 8 ngôn ngữ |

Seed mới nằm ở `scripts/postgresql/academy-v2/`.

## 6. Cách apply

```bash
cd moovpark-backend
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 \
  -f scripts/postgresql/academy-v2/apply_academy_v2.sql
```

Seed chỉ upsert, không xoá bài và **không ghi đè `video_url`** đang có trên production.
Nếu CHECK số lesson fail vì DB còn bài legacy,
chạy file `drop_academy_<role>_legacy_lessons.sql` tương ứng **một lần** rồi chạy
lại. Không chạy các file drop đó sau khi đã lên v2 vì keep-list của chúng là của
v1.

Kiểm tra sau apply:

```sql
select slug, audience_roles, access_mode, lesson_count
from academy_courses order by sort_order;

select c.slug, count(distinct m.id) chapters, count(l.id) lessons,
       count(*) filter (where l.lesson_type='VIDEO') videos
from academy_courses c
join academy_modules m on m.course_id=c.id
left join academy_lessons l on l.module_id=m.id
group by c.slug order by c.slug;
```

## 7. Kiểm tra đã chạy

- Nâng cấp thật từ seed v1 lên v2 trên PostgreSQL local: 10 khoá v1 → 11 khoá v2,
  không còn lesson trùng, không còn slug nháp.
- 11/11 khoá đủ 8 ngôn ngữ ở `title`, `summary`, `description`.
- 96/96 lesson nội dung đủ 8 ngôn ngữ; 0 lỗi `invalid_i18n`, `invalid_json`,
  `invalid_option_keys`, `invalid_access` trong seed verification.
- Kiểm route của 15 bài mới bằng `hasRouteAccess`: tất cả khớp role hiện tại.
- Sửa ba claim cũ sai: `moovpass-and-gate-scans`, `payroll-and-plan`,
  `hyper-inbox-banner-and-ai`. Đổi access policy của bài/quiz MoovPass từ
  `WEBSITE_ROOT` sang `ROOT_COMMON` vì MoovPass là `PlanFeature.allowMoovpass`,
  không phải quà của Website add-on.
- `npx tsc --noEmit` và eslint trên các file admin đã sửa: pass.

## 9. Sổ tay PDF theo vai trò

Mỗi khoá có một PDF tổng, tiếng Việt, dùng kèm video/bài học:

- 11 file trong `moovpark-web/public/academy-pdfs/`.
- Bản public trên GCS: `https://storage.googleapis.com/moovpark-media/web/academy-handbooks/<slug>.pdf`.
- Link được gắn vào `description_i18n` của từng khoá bằng
  `scripts/postgresql/academy-v2/attach_handbook_links.sql`, nên người học thấy
  ngay trên trang khoá kể cả trước khi deploy frontend.
- Nút tải PDF trên trang khoá dùng cùng URL GCS.

Sinh lại toàn bộ:

```bash
cd moovpark-backend
node scripts/academy/v2/build-role-handbooks.mjs
```

PDF có mục lục, toàn bộ nội dung bài, đường dẫn mở đúng màn hình phần mềm và
bảng tổng hợp màn hình thực hành ở cuối.

## 11. Production đã apply

- Ngày apply: 2026-12-09.
- Backup trước khi apply:
  `/home/moovpark/backups/moovpark-db-20261209-before-academy-v2.dump`.
- Seed pack trên VPS: `/home/moovpark/academy-v2/`.
- Kết quả: 11 khoá published, 96 video lesson, 62 quiz; 8 ngôn ngữ đủ ở course
  và 96/96 lesson.
- Frontend:
  - commit `af226c6d` — PDF button + admin controls;
  - commit `92650b78` — PDF button dùng bucket public;
  - Vercel production deploy success.
- PDF public:
  `https://storage.googleapis.com/moovpark-media/web/academy-handbooks/<slug>.pdf`.
- Course description trên production đã có link PDF cho cả 8 ngôn ngữ.
- Video URL hiện có trên production: 37/96 video lesson. Còn **59 video thiếu
  URL** (17 OPERATIONS, 6 PARTNER, 5 PARENT, 4 TEACHER, 3 RECEPTION, 7 ACADEMIC,
  6 SALES, 6 ACCOUNTANT, 1 HR, 2 GATE_SCANNER, 2 CASHIER).

## 12. Học nhanh (quick learn) — rà soát 2026-12-09

Lỗi khớp path cũ:

- Bài có `practicePath` đúng `/admin` bị so khớp tiền tố nên hiện trên **mọi**
  màn admin, không chỉ dashboard.
- `/admin/classes` cũng khớp nhầm `/admin/classes-archive` vì so khớp chuỗi thô.
- `practicePath` có query `?tab=shift` không khớp pathname không query.

Đã sửa `AcademyHelpServiceImpl`:

- So khớp theo **đoạn path**: bằng chính nó hoặc màn con `/`.
- Bài `/admin` chỉ khớp đúng dashboard.
- Bỏ query/hash khi so khớp.
- Thêm unit test `AcademyHelpServiceImplPathTest`.

Đã sửa dữ liệu:

- Bài cũ `center-root-overview` đổi path `/admin` → `/admin/settings`, tiêu đề
  thành “Tổng quan chuỗi, hồ sơ trung tâm và màn Lớp học”.
- Dashboard vì vậy chỉ còn gợi ý bài dashboard v2 đúng màn; không còn chen bài
  cũ vào mọi trang con.

## 13. Video 21 bài mới (2026-12-09)

Đã quay screencast 21 video bài mới:

- **Toàn bộ nội dung video bằng tiếng Anh**: title card, TTS voiceover và giao diện phần mềm đều dùng locale EN.
- Có intro/outro thương hiệu MoovPark giống video cũ:
  - intro logo MoovPark trên nền navy + line cam;
  - outro “Thank you for learning” + academy.moovpark.com.
- 1440×900 cho admin, 480×900 cho Moov Family / Moov Teacher.
- Thời lượng 62–99 giây/video, gồm cả intro/outro.
- File trên bucket public:
  `https://storage.googleapis.com/moovpark-media/web/academy-videos/<slug>.mp4`
- Seed apply tự gắn `video_url` + duration bằng
  `scripts/postgresql/academy-v2/attach_academy_v2_videos.sql`.
- Production sau khi gắn: 58/96 video lesson có URL, còn 38 bài cũ thiếu.

## 14. Việc còn lại

1. Dán `video_url` và kiểm player cho 96 bài; ưu tiên 21 bài mới + 18 bài
   OPERATIONS vừa đổi type.
2. Xem `docs/ACADEMY_V2_VIDEO_PLAN.md` để quyết định quay lại 51 bài cũ có route
   đổi sau ngày viết script.
3. Cân nhắc thêm cột “video coverage / 8-language coverage” vào danh sách
   `/admin/academy`; hiện chỉ builder hiện badge thiếu video.
4. Đưa 21 bản dịch mới qua người bản ngữ duyệt trước khi coi là bản cuối.
5. Loại seed CENTER/COMPLEX legacy khỏi deploy; chỉ dùng OPERATIONS.
