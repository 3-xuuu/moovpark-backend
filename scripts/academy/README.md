# Academy content pipeline

## Academy v2 (MoovOS 2026-12)

Nội dung v2 nằm ở `content/v2/` và seed ở `../postgresql/academy-v2/`.
Đây là bộ đang dùng để thay thế pipeline role cũ.

```bash
cd moovpark-backend
node scripts/academy/v2/build-v2.mjs
ACADEMY_CONTENT_DIR=scripts/academy/content/v2 \
ACADEMY_SKIP_TRANSLATIONS=1 \
ACADEMY_SEED_DIR=scripts/postgresql/academy-v2 \
  node scripts/academy/emit-seed.mjs operations partner parent teacher \
    reception academic sales accountant hr gate-scanner cashier
node scripts/academy/v2/build-video-plan.mjs
node scripts/academy/v2/build-new-video-scripts.mjs
node scripts/academy/v2/build-role-handbooks.mjs
```

PDF sổ tay vai trò ghi vào `moovpark-web/public/academy-pdfs/` và được upload
lên `gs://moovpark-media/web/academy-handbooks/`. Link PDF cũng được gắn vào mô
tả khoá bằng `scripts/postgresql/academy-v2/attach_handbook_links.sql` (apply
file tự chạy cuối).

`build-v2.mjs` đọc nội dung cũ + catalog dịch cũ, ghép 21 bài mới, sửa
OPERATIONS sang `VIDEO`, rồi ghi file 8 ngôn ngữ. Vì vậy `emit-seed` phải chạy
với `ACADEMY_SKIP_TRANSLATIONS=1`; đừng chạy translator lên file v2 nếu không
muốn ghi đè bản đã kiểm.

Apply:

```bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 \
  -f scripts/postgresql/academy-v2/apply_academy_v2.sql
```

Audit và kế hoạch video:
`docs/ACADEMY_MOOVOS_AUDIT_2026-12.md`, `docs/ACADEMY_V2_VIDEO_PLAN.md`,
`docs/ACADEMY_V2_NEW_VIDEO_SCRIPTS.md`.

## Bản dịch Academy (8 ngôn ngữ)

Academy public hỗ trợ đủ `vi`, `en`, `zh`, `th`, `id`, `ms`, `fr`, `es`.
Nguồn course vẫn giữ bản viết chính trong `content/*.mjs`; các bản dịch được sinh và
checkpoint tại `translations/<role>.json`. `audit-content.mjs` và `emit-seed.mjs` tự
overlay catalog này, đồng thời dừng nếu thiếu ngôn ngữ, catalog đã stale hoặc locale
khác còn lẫn văn xuôi tiếng Việt.

```bash
# Xem số field/ký tự cần dịch, không gọi AI service
node scripts/academy/translate-content.mjs --dry-run

# Bổ sung riêng hai ngôn ngữ mới
node scripts/academy/translate-content.mjs --new-langs-only

# Sửa zh/th/id/ms của các role từng dùng bản dịch placeholder
node scripts/academy/translate-content.mjs --repair-existing-only

# Luôn audit trước khi sinh seed
node scripts/academy/audit-content.mjs operations partner parent teacher sales accountant reception academic hr gate-scanner
node scripts/academy/emit-seed.mjs operations partner parent teacher sales accountant reception academic hr gate-scanner
```

Script dịch gọi `POST /api/content/translate` của moovpark-ai-service (đọc `APP_AI_SERVICE_URL`
và `APP_AI_SERVICE_KEY` từ `.env`, mặc định `http://localhost:8090`), bảo vệ tên sản phẩm/menu/route bằng
HTML `notranslate`, lưu sau từng batch, mỗi lượt một ngôn ngữ. Không gọi lại AI
khi source và catalog không đổi. Kịch bản quay/voice-over là tiếng Việt nên
không cần sinh lại chỉ vì bổ sung locale; chỉ sinh lại khi nội dung tiếng Việt hoặc
cấu trúc lesson thay đổi.

## Course vận hành hợp nhất (CENTER + COMPLEX)

Nguồn `content/operations.mjs` ghép hai nhánh nội dung root thành một course
`moovpark-operations-academy`, sau đó gắn quyền theo từng lesson. Đây là course nên dùng cho triển khai mới;
course PARTNER chi nhánh vẫn giữ riêng và không bị archive.

Output hiện được gom còn **18 bài nội dung + 7 quiz = 25 lesson**. Các chapter không phải mốc kiểm tra
có thể không có quiz; `emit-seed.mjs` hỗ trợ quiz chapter dạng optional cho cấu trúc này.

```bash
cd moovpark-backend
node scripts/academy/audit-content.mjs operations
node scripts/academy/emit-seed.mjs operations
node scripts/academy/build-operations-video-script.mjs
```

Apply migration lesson policy trước, sau đó chạy
`scripts/postgresql/seed_academy_operations_courses_quizzes.sql`. Xem ma trận quyền và quy trình archive an toàn tại
`docs/ACADEMY_OPERATIONS_UNIFIED_COURSE.md`.

Kịch bản quay course gộp được sinh ra workspace `docs/ACADEMY_OPERATIONS_VIDEO_SCRIPT.md`; bản chỉ có
lời thoại cho giọng đọc AI nằm ở `docs/ACADEMY_OPERATIONS_VOICEOVER.md`. Mỗi lesson nội dung là một video,
quiz không quay. Kịch bản PARTNER vẫn là file riêng như trước.

## Pipeline video CENTER

Course `moovpark-for-center-owner` gộp **26 bài → 10 bài**, mỗi bài đúng 1 video 3–10 phút.

Nội dung bài phải dạy đủ những gì quiz chương hỏi (`pass_score = 70`). Thêm câu quiz mà không
thêm nội dung vào phần dẫn của bài là làm học viên rớt oan — `build-center-video-script.mjs`
chỉ đọc thành lời **phần dẫn** (trước heading `###` đầu tiên) và bullet "Quy trình thao tác",
nên fact mới phải nằm ở phần dẫn mới lên video.

Bài gộp emit ra với `lesson_type = 'VIDEO'` (đặt ở `merge-center-lessons.mjs`), **không phải**
`ARTICLE`. Lý do: `lesson-viewer-client.tsx` chỉ render player khi type là `VIDEO|EMBED`, mà
seed có `ON CONFLICT ... lesson_type = EXCLUDED.lesson_type` — để `ARTICLE` thì dán `video_url`
xong vẫn không hiện video, và mỗi lần chạy lại seed sẽ ép ngược im lặng. `video_url` KHÔNG nằm
trong danh sách `DO UPDATE` nên re-seed không xoá URL đã dán.

## File nào là nguồn

| File | Vai trò |
|---|---|
| `content/center.source24.mjs` | **Nguồn viết nội dung**. 24 chủ đề gốc, 6 ngôn ngữ. Sửa chữ nghĩa ở đây. |
| `center-groups.mjs` | Chủ đề nào gộp vào video nào, đường dẫn thực hành, thời lượng mục tiêu. |
| `center-video-notes.mjs` | Ghi chú quay màn hình + các bước demo, khoá theo slug bài gốc. |
| `content/center.mjs` | **Sinh tự động** — đừng sửa tay, chạy `merge-center-lessons.mjs` sẽ ghi đè. |

Các role khác (teacher, reception…) vẫn giữ mô hình cũ: `content/<role>.mjs` là nguồn viết trực tiếp.

PARTNER dùng cùng pattern gộp với CENTER:

| File | Vai trò |
|---|---|
| `content/partner.source24.mjs` | Nguồn 24 bài, 6 ngôn ngữ. |
| `partner-groups.mjs` | Định nghĩa 8 video, slug, nhóm bài và thời lượng. |
| `merge-partner-lessons.mjs` | Gộp nguồn thành `content/partner.mjs`. |
| `build-partner-video-script.mjs` | Sinh kịch bản quay PARTNER theo 8 video đã gộp. |
| `content/partner.mjs` | Sinh tự động; không sửa tay. |

PARENT dùng 16 bài dài sẵn có làm nguồn trong `content/parent.mjs`, sau đó
`parent-video-course.mjs` tổ chức lại thành đúng 6 lesson `VIDEO` theo
`docs/ACADEMY_PARENT_VIDEO_SCRIPT.md`. Quiz cũng nằm trong transform này: 6 chương × 6 câu.

Sinh lại seed PARENT:

```bash
cd moovpark-backend
node scripts/academy/audit-content.mjs parent
node scripts/academy/emit-seed.mjs parent
```

Khi database đã có bản 16 ARTICLE cũ, chạy
`drop_academy_parent_legacy_lessons.sql` trước seed PARENT.

## Chạy lại toàn bộ

```bash
cd moovpark-backend/scripts/academy
node merge-center-lessons.mjs      # source24 + groups -> content/center.mjs (10 bài)
node emit-seed.mjs center          # content/center.mjs -> ../postgresql/seed_academy_center_courses_quizzes.sql
node build-center-video-script.mjs # -> docs/ACADEMY_CENTER_VIDEO_SCRIPT.md + docs/ACADEMY_CENTER_VOICEOVER.md
```

Sinh lại PARTNER:

```bash
cd moovpark-backend/scripts/academy
node merge-partner-lessons.mjs
node emit-seed.mjs partner
node build-partner-video-script.mjs
```

## Hai file kịch bản, đừng lẫn

| File | Cho ai | Chứa gì |
|---|---|---|
| `docs/ACADEMY_CENTER_VIDEO_SCRIPT.md` | người quay | lời thoại + bảng cảnh quay từng bước + khung hình + chuẩn bị trước khi ghi |
| `docs/ACADEMY_CENTER_VOICEOVER.md` | giọng đọc AI | CHỈ chữ cần đọc, không mốc giờ, không bảng, không đường dẫn |

Bản voiceover đi thẳng vào TTS nên `speakable()` trong build script quét sạch markdown,
gạch dài và ngoặc kép cong, nhưng **giữ dòng trống** — TTS lấy dòng trống làm chỗ ngắt hơi.
Đừng thêm dòng không-đọc nào vào file đó; AI sẽ đọc nó lên.

Chỉ dẫn thao tác nằm ở `center-video-notes.mjs`, mỗi bước là `{ do, shot }` và mỗi bài có
`prep` (chuẩn bị trước khi ghi) + `finish` (cảnh kết quả bắt buộc). Chúng KHÔNG bao giờ được
trộn vào lời thoại — trước đây bị trộn, người đọc sẽ đọc luôn cả chỉ dẫn thành tiếng.

Ba lệnh phải chạy đúng thứ tự: `emit-seed` và `build-center-video-script` đều đọc `content/center.mjs`.

## Quay video cần HAI tài khoản

Không tài khoản nào thấy đủ menu cho cả 9 video — `build-center-video-script.mjs` tự sinh dòng
"Tài khoản quay" cho từng video dựa trên hằng số `HYPER_ONLY_SCREENS` / `HYPER_HIDDEN_SCREENS`.
Nguồn của hai hằng số đó là `moovpark-web/src/libs/role-config.ts`:

| Màn | Ai thấy |
|---|---|
| `/admin/moovpass`, `/admin/ai-assistant`, `/admin/inbox` | chỉ cây COMPLEX hoặc CENTER gói Hyper License |
| `/admin/subscription` | có menu ở CENTER thường; **ẩn** ở CENTER gói Hyper License |

Đổi gate ở `role-config.ts` thì sửa hai hằng số này theo, kẻo kịch bản chỉ sai tài khoản.

## Apply lên DB

**Drop trước, seed sau** — thứ tự này bắt buộc:

```sql
\i scripts/postgresql/drop_academy_center_legacy_lessons.sql
\i scripts/postgresql/seed_academy_center_courses_quizzes.sql
```

Seed tự verify trong cùng transaction bằng `CHECK(lessons=13)`. Chạy seed lúc 24 bài cũ còn
trong DB thì đếm ra 37 (24 cũ + 7 mới + 6 quiz) → vỡ CHECK → **ROLLBACK cả seed**, không apply
được gì. Đây là lỗi thật gặp trên prod 2026-08-18.

Seed chỉ **upsert**, không tự xoá bài thừa. Script drop giữ đúng 13 slug (7 bài + 6 quiz cuối
chương) và xoá mọi lesson khác của course; 6 slug quiz nằm trong danh sách giữ nên quiz và câu
hỏi không bị đụng. Giữa hai bước, course tạm chỉ còn 6 quiz không có bài — chạy liền tay.

`academy_lesson_progress`, `academy_quizzes`, `academy_quiz_*` đều `ON DELETE CASCADE`;
`academy_enrollments.last_lesson_id` là `ON DELETE SET NULL` nên tiến độ học cũ trỏ vào bài
đã xoá sẽ tự về null, không vỡ FK.

Sinh lại danh sách slug trong script drop khi đổi `center-groups.mjs`: mở file SQL và sửa
khối `INSERT INTO _center_keep_lessons` cho khớp output của `merge-center-lessons.mjs`.

PARTNER cũng chạy drop trước, seed sau:

```sql
\i scripts/postgresql/drop_academy_partner_legacy_lessons.sql
\i scripts/postgresql/seed_academy_partner_courses_quizzes.sql
```

Khi đổi `partner-groups.mjs`, cập nhật danh sách slug giữ lại trong
`drop_academy_partner_legacy_lessons.sql` cho khớp 8 video + 6 quiz.

## Các role nhân viên

Bảy role `TEACHER`, `RECEPTION`, `ACADEMIC`, `SALES`, `ACCOUNTANT`, `HR` và
`GATE_SCANNER` dùng chung pattern **một chapter = một VIDEO**. Nguồn chi tiết
nằm trong `content/<role>.source.mjs`; `content/<role>.mjs` là file sinh tự động.

| File | Vai trò |
|---|---|
| `staff-role-groups.mjs` | Slug và thời lượng video của từng role. |
| `staff-role-source-corrections.mjs` | Overlay đối chiếu route, control và backend guard; loại claim chưa được source hỗ trợ trước khi sinh output. |
| `merge-staff-role-lessons.mjs` | Gộp source thành lesson VIDEO. |
| `build-staff-role-video-scripts.mjs` | Sinh 7 file `docs/ACADEMY_<ROLE>_VIDEO_SCRIPT.md`. |
| `build-staff-role-drop-scripts.mjs` | Sinh 7 script dọn lesson legacy. |

Chạy lại toàn bộ:

```bash
cd moovpark-backend
node scripts/academy/merge-staff-role-lessons.mjs
node scripts/academy/audit-content.mjs teacher reception academic sales accountant hr gate-scanner
node scripts/academy/emit-seed.mjs teacher reception academic sales accountant hr gate-scanner
node scripts/academy/build-staff-role-video-scripts.mjs
node scripts/academy/build-staff-role-drop-scripts.mjs
```

Khi apply database đã có course cũ, luôn chạy file
`drop_academy_<role>_legacy_lessons.sql` trước file seed cùng role.

Apply PARENT và TEACHER cùng một lần bằng psql:

```bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 \
  -f scripts/postgresql/apply_academy_parent_teacher_video_courses.sql
```

Số video hiện tại: TEACHER 6, RECEPTION 6, ACADEMIC 7, SALES 4,
ACCOUNTANT 3, HR 3 và GATE_SCANNER 2. Bằng chứng chức năng và các mismatch
frontend/backend được ghi tại
[`docs/ACADEMY_STAFF_SOURCE_AUDIT.md`](../../../docs/ACADEMY_STAFF_SOURCE_AUDIT.md).

## Chuyện đã gộp thế nào

- `vi`: bỏ heading lặp "Khi nào dùng bài này" (24 lần), bullet quy trình nằm thẳng dưới từng phần,
  "Lỗi cần tránh" của cả nhóm gom về một khối cuối bài. Nội dung tiếng Việt ngắn đi ~23%.
- 5 ngôn ngữ còn lại: nối nguyên văn, hạ `###` → `####`, bỏ đuôi tự sinh của bản `zh`
  (`### 快速检查` và dòng `运营备注:`). Không dịch lại gì cả.
- Kịch bản quay **không đọc** bullet "Quy trình thao tác": nó trùng ý với các bước demo,
  đọc cả hai chính là thứ làm video cũ phình dài. Bullet chuyển xuống mục "Ghi chú quay".

## Script một lần, đã dùng xong

`add-center-online-payment-lesson.mjs`, `update-center-video-ready-content.mjs`,
`soften-vietnamese-content.mjs`, `convert-seed-to-content.mjs`, `parse-seed.mjs` viết cho
cấu trúc 24 bài. Chúng chạy trên `content/center.mjs` cũ — muốn dùng lại phải trỏ sang
`content/center.source24.mjs`, đừng chạy thẳng vào file đã gộp.

## Liên quan

- Kịch bản quay: [`docs/ACADEMY_CENTER_VIDEO_SCRIPT.md`](../../../docs/ACADEMY_CENTER_VIDEO_SCRIPT.md)
- Setup OBS, bumper, ghép video: [`academy-video-assets/README.md`](../../../academy-video-assets/README.md)
