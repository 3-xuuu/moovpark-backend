-- Generated from docs/ACADEMY_CENTER_COURSES.md and docs/ACADEMY_CENTER_QUIZZES.md
-- PostgreSQL / idempotent non-destructive upsert
-- Requires Flyway migrations through V20260811_02.
-- The six courses are published for CENTER by default; change TRUE to FALSE below for draft mode.

BEGIN;

-- Plain SQL guard: compatible with HeidiSQL's semicolon-based batch splitter.
CREATE TEMP TABLE _academy_seed_schema_guard (
    academy_tables_ready BOOLEAN NOT NULL,
    options_i18n_ready BOOLEAN NOT NULL,
    CONSTRAINT academy_tables_must_exist CHECK (academy_tables_ready),
    CONSTRAINT academy_options_i18n_must_exist CHECK (options_i18n_ready)
) ON COMMIT DROP;
INSERT INTO _academy_seed_schema_guard
SELECT to_regclass('academy_courses') IS NOT NULL
       AND to_regclass('academy_quiz_questions') IS NOT NULL,
       EXISTS (
           SELECT 1 FROM information_schema.columns
           WHERE table_schema = current_schema()
             AND table_name = 'academy_quiz_questions'
             AND column_name = 'options_i18n'
       );

-- Safe TEXT -> JSONB conversion for legacy/malformed i18n values.
-- A bad old value must not abort the whole seed transaction.
CREATE OR REPLACE FUNCTION pg_temp.academy_safe_jsonb(value TEXT)
RETURNS JSONB
LANGUAGE plpgsql
IMMUTABLE
AS 'DECLARE
    parsed JSONB;
BEGIN
    IF value IS NULL OR BTRIM(value) = '''' THEN
        RETURN ''{}''::jsonb;
    END IF;
    parsed := value::jsonb;
    IF jsonb_typeof(parsed) <> ''object'' THEN
        RETURN ''{}''::jsonb;
    END IF;
    RETURN parsed;
EXCEPTION WHEN OTHERS THEN
    RETURN ''{}''::jsonb;
END';

CREATE TEMP TABLE _academy_seed_courses (
    slug TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT, description TEXT,
    level TEXT NOT NULL, sort_order INTEGER NOT NULL, estimated_min INTEGER NOT NULL,
    lesson_count INTEGER NOT NULL, publish BOOLEAN NOT NULL
) ON COMMIT DROP;
INSERT INTO _academy_seed_courses VALUES
    ('chain-model-center-and-branches', 'Mô hình chuỗi: trung tâm và chi nhánh', 'Việc nào bạn làm, việc nào chi nhánh làm — biết trước thì đỡ mất thời gian đi tìm màn hình không tồn tại.', 'Tài khoản chủ trung tâm không có màn Lớp học, Đăng ký hay Xếp lịch, và đó là thiết kế chứ không phải thiếu quyền. Khoá này vẽ rõ ranh giới hai tầng, hướng dẫn mở chi nhánh, uỷ quyền từng phần, và đọc dashboard tổng hợp. Học xong bạn biết chính xác việc gì phải giao xuống chi nhánh.', 'BEGINNER', 10, 18, 4, TRUE),
    ('shared-resources-people-across-chain', 'Nguồn lực dùng chung: người của cả chuỗi', 'Giáo viên, học viên và nhân sự đều neo ở trung tâm gốc — hiểu điều này thì hết cảnh tạo hồ sơ trùng.', 'Một giáo viên dạy ba chi nhánh vẫn phải là một hồ sơ duy nhất, nếu không bạn mất khả năng nhìn tổng tải của họ. Khoá này đi qua ba pool dùng chung, sáu vai trò nhân viên, tuyển dụng, và công cụ tự soạn tài liệu đào tạo nội bộ.', 'INTERMEDIATE', 20, 17, 4, TRUE),
    ('attendance-and-moovpass-chainwide', 'Điểm danh và MoovPass toàn chuỗi', 'Bạn không ghi điểm danh, nhưng bạn là người phải giải thích khi con số trông sai.', 'Giáo viên và chi nhánh ghi điểm danh, còn bạn đọc số tổng hợp và cầm cấu hình MoovPass của cả chuỗi. Khoá này giải thích số liệu hình thành từ đâu, bốn tab báo cáo trả lời câu hỏi gì, lượt MoovPass được cấp lúc nào, và ba sự cố quét cổng chiếm gần hết số ca.', 'INTERMEDIATE', 30, 17, 4, TRUE),
    ('finance-and-subscription', 'Tài chính và gói cước', 'Tiền của cả chuỗi chảy qua tay bạn — biết nó vào sổ lúc nào và hạn mức chặn ở đâu.', 'Chi nhánh thu học phí và chuẩn bị biến động lương, nhưng trung tâm gốc vẫn giữ quyền duyệt tài khoản nhận tiền, bảng lương và chi tiền. Khoá này đi qua ngân hàng, hoá đơn, doanh thu, lương và hạn mức gói.', 'INTERMEDIATE', 40, 22, 5, TRUE),
    ('admissions-and-communications', 'Tuyển sinh và truyền thông', 'Khách để lại thông tin rồi thì ai gọi, gọi khi nào, và giữ liên lạc bằng gì.', 'Phần lớn khách quan tâm bị mất không phải vì tư vấn dở mà vì không ai gọi lại. Khoá này đi qua hộp thư chung nơi mọi yêu cầu đổ về, banner và trợ lý AI, cùng cách gửi thông báo đúng người thay vì gửi tràn.', 'INTERMEDIATE', 50, 12, 3, TRUE),
    ('reports-certificates-and-reviews', 'Báo cáo, chứng chỉ và đánh giá', 'Những thứ phụ huynh cầm về nhà — và những thứ họ nói lại về bạn.', 'Báo cáo học tập và chứng chỉ là sản phẩm hữu hình duy nhất phụ huynh nhận được sau một kỳ, nên chúng quyết định cảm nhận về chất lượng nhiều hơn ta tưởng. Mẫu do trung tâm dựng, nội dung do giáo viên điền — khoá này đi qua cách dựng mẫu dùng chung cho cả chuỗi và cách đọc đánh giá phản hồi.', 'INTERMEDIATE', 60, 12, 3, TRUE);

INSERT INTO academy_courses AS existing (
    slug, title, title_i18n, summary, summary_i18n, description, description_i18n,
    audience_roles, level, source_lang, partner_id, is_published, is_mandatory,
    estimated_min, lesson_count, sort_order, access_mode, created_at, updated_at
)
SELECT slug, title, jsonb_build_object('vi', title)::text,
       summary, jsonb_build_object('vi', summary)::text,
       description, jsonb_build_object('vi', description)::text,
       'CENTER', level, 'vi', NULL, publish, FALSE,
       estimated_min, lesson_count, sort_order, 'ROLE_LOCKED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _academy_seed_courses
ON CONFLICT (slug) DO UPDATE SET
    title = EXCLUDED.title,
    title_i18n = (pg_temp.academy_safe_jsonb(existing.title_i18n) || jsonb_build_object('vi', EXCLUDED.title))::text,
    summary = EXCLUDED.summary,
    summary_i18n = (pg_temp.academy_safe_jsonb(existing.summary_i18n) || jsonb_build_object('vi', EXCLUDED.summary))::text,
    description = EXCLUDED.description,
    description_i18n = (pg_temp.academy_safe_jsonb(existing.description_i18n) || jsonb_build_object('vi', EXCLUDED.description))::text,
    audience_roles = 'CENTER', level = EXCLUDED.level, source_lang = 'vi',
    partner_id = NULL, is_published = EXCLUDED.is_published, is_mandatory = FALSE,
    estimated_min = EXCLUDED.estimated_min, lesson_count = EXCLUDED.lesson_count,
    sort_order = EXCLUDED.sort_order, access_mode = 'ROLE_LOCKED', updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE _academy_seed_modules (
    course_slug TEXT NOT NULL, sort_order INTEGER NOT NULL, title TEXT NOT NULL
) ON COMMIT DROP;
INSERT INTO _academy_seed_modules VALUES
    ('chain-model-center-and-branches', 1, 'Hai tầng, hai việc'),
    ('chain-model-center-and-branches', 2, 'Mở và giao việc cho chi nhánh'),
    ('shared-resources-people-across-chain', 1, 'Ba pool dùng chung'),
    ('shared-resources-people-across-chain', 2, 'Tìm người và đào tạo người'),
    ('attendance-and-moovpass-chainwide', 1, 'Đọc số điểm danh'),
    ('attendance-and-moovpass-chainwide', 2, 'MoovPass'),
    ('finance-and-subscription', 1, 'Dòng tiền và lương'),
    ('finance-and-subscription', 2, 'Nhìn tổng thể và mở rộng'),
    ('admissions-and-communications', 1, 'Khách đến từ đâu'),
    ('admissions-and-communications', 2, 'Giữ liên lạc'),
    ('reports-certificates-and-reviews', 1, 'Sản phẩm gửi phụ huynh'),
    ('reports-certificates-and-reviews', 2, 'Nghe lại từ phụ huynh');

UPDATE academy_modules AS module SET
    title = seed.title,
    title_i18n = (pg_temp.academy_safe_jsonb(module.title_i18n) || jsonb_build_object('vi', seed.title))::text,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_seed_modules seed
JOIN academy_courses course ON course.slug = seed.course_slug
WHERE module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.sort_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_modules (course_id, title, title_i18n, sort_order, created_at, updated_at)
SELECT course.id, seed.title, jsonb_build_object('vi', seed.title)::text,
       seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _academy_seed_modules seed
JOIN academy_courses course ON course.slug = seed.course_slug
WHERE NOT EXISTS (
    SELECT 1 FROM academy_modules module
    WHERE module.course_id = course.id AND module.sort_order = seed.sort_order
);

CREATE TEMP TABLE _academy_seed_lessons (
    course_slug TEXT NOT NULL, module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,
    slug TEXT NOT NULL, title TEXT NOT NULL, lesson_type TEXT NOT NULL, content_html TEXT NOT NULL,
    practice_path TEXT, practice_label TEXT, duration_sec INTEGER NOT NULL
) ON COMMIT DROP;
INSERT INTO _academy_seed_lessons VALUES
    ('chain-model-center-and-branches', 1, 1, 'why-you-dont-see-classes-menu', 'Vì sao bạn không thấy màn Lớp học', 'ARTICLE', '## Trung tâm không dạy học — chi nhánh dạy

Trong MoovPark, tài khoản **chủ trung tâm** quản trị cả chuỗi, còn việc dạy học hằng ngày diễn ra ở **chi nhánh**. Đây là lý do menu của bạn không có Chương trình, Khoá học, Lớp học, Lịch học, Đăng ký và Phân công giáo viên.

Không phải bạn thiếu quyền. Những màn đó nằm trong tài khoản quản lý chi nhánh, vì chỉ ở đó mới trả lời được các câu hỏi cụ thể: lớp này ai dạy, buổi nào, phòng nào.

### Bạn làm những việc này

- Mở chi nhánh và cấp tài khoản quản lý cho họ.
- Giữ hồ sơ giáo viên và học viên dùng chung cho cả chuỗi.
- Tuyển nhân sự.
- Cầm tài khoản ngân hàng, hoá đơn và gói cước.
- Đọc báo cáo tổng hợp của mọi cơ sở.
- Gửi thông báo, quản Banner và trợ lý Moov AI.

### Chi nhánh làm những việc này

- Dựng chương trình và khoá học.
- Mở lớp và xếp lịch.
- Nhận đăng ký, xác nhận thanh toán.
- Phân công giáo viên vào lớp.
- Ghi điểm danh từng buổi.

### Trung tâm chỉ có một cơ sở thì sao

Vẫn cần một chi nhánh. Chuỗi một điểm vẫn là chuỗi — bạn tạo một chi nhánh rồi vận hành trong đó. Đừng chờ tới khi mở cơ sở thứ hai mới tạo, vì dữ liệu đã phát sinh sẽ phải chuyển sang.

### Bạn muốn tự làm việc của chi nhánh

Đăng nhập bằng tài khoản quản lý của chi nhánh đó. Một người giữ hai tài khoản là chuyện bình thường ở trung tâm nhỏ.', '/admin', 'Mở Dashboard', 300),
    ('chain-model-center-and-branches', 1, 2, 'reading-the-chain-dashboard', 'Đọc dashboard chuỗi', 'ARTICLE', '## Số trên dashboard của bạn là số cộng dồn

Mọi con số ở tài khoản trung tâm đều là tổng của trung tâm gốc cộng toàn bộ chi nhánh trực thuộc. Người đứng ở chi nhánh chỉ thấy phần của họ.

Phạm vi này lấy từ *tài khoản đăng nhập*, không phải từ bộ lọc trên màn hình. Vì vậy không có cách nào lọc để xem sang trung tâm khác, và cũng không có cách nào để chi nhánh tự mở rộng tầm nhìn của mình.

### Số bất thường thì soi theo thứ tự này

1. Có chi nhánh nào mới mở, kéo trung bình xuống không.
2. Có chi nhánh nào ngừng nhập liệu không — số 0 thường là không ai nhập, hiếm khi là không có học viên.
3. So doanh thu với tỉ lệ đi học. Hai chỉ số này lệch nhau lâu là dấu hiệu có vấn đề vận hành.

### Đừng dùng dashboard làm báo cáo

Dashboard để nhìn nhanh mỗi sáng. Khi cần con số đưa vào cuộc họp thì mở màn Báo cáo, Điểm danh hoặc Doanh thu — ở đó mới lọc được theo kỳ và theo chi nhánh.', '/admin', 'Mở Dashboard', 240),
    ('chain-model-center-and-branches', 2, 1, 'opening-a-new-branch', 'Mở chi nhánh mới', 'ARTICLE', '## Ba việc phải làm theo đúng thứ tự

1. **Tạo chi nhánh** ở màn Chi nhánh, khai tên và địa chỉ.
2. **Cấp tài khoản quản lý** cho chi nhánh đó — người này sẽ dựng chương trình và mở lớp.
3. **Bật uỷ quyền** cho những mảng bạn cho phép họ tự quản.

Bỏ bước 2 là lỗi hay gặp nhất: chi nhánh tồn tại trên danh sách nhưng không ai vào được để mở lớp, và bạn ngồi chờ số liệu mãi không lên.

### Hạn mức chi nhánh

Số chi nhánh mở được phụ thuộc gói cước. Chạm trần là hệ thống **không cho tạo thêm**, không phải cảnh báo rồi vẫn qua. Cần thêm thì mua suất chi nhánh — xem bài về gói cước ở khoá Tài chính.

### Đóng một cơ sở

Đừng xoá chi nhánh đang có dữ liệu. Toàn bộ lịch sử học phí, điểm danh và học viên neo vào đó. Ngừng vận hành thì dừng nhận đăng ký mới và đóng các lớp, giữ nguyên bản ghi để còn tra cứu.', '/admin/partners', 'Mở màn Chi nhánh', 240),
    ('chain-model-center-and-branches', 2, 2, 'delegating-modules-to-branches', 'Uỷ quyền từng phần cho chi nhánh', 'ARTICLE', '## Không phải chọn giữa khoá hết và mở hết

Mặc định, các nguồn lực dùng chung nằm ở trung tâm gốc: nhân sự, học viên, tài khoản ngân hàng, chứng chỉ, báo cáo, MoovPass, thông báo. Bạn bật **từng mảng, cho từng chi nhánh** khi thấy họ đủ tin cậy để tự quản.

Cách làm này để bạn mở dần theo thời gian, thay vì phải quyết một lần cho tất cả ngay ngày đầu.

### Hai điểm hay bị hiểu nhầm

- **Tài khoản ngân hàng** — chi nhánh chưa khai riêng thì tự dùng tài khoản của trung tâm gốc. Đây là dự phòng cố ý, không phải lỗi. Khi chi nhánh bắt đầu tự hạch toán thì khai riêng, không thì tiền các nơi dồn về một tài khoản và mất đường đối chiếu.
- **Thông báo** — chi nhánh được uỷ quyền vẫn chỉ gửi được tới các lớp của chính chi nhánh đó. Chặn cố ý, để tin của một cơ sở không tràn sang cơ sở khác.
- **Tuyển dụng** — chi nhánh tự đăng tin và xử lý ứng viên của mình; trung tâm gốc vẫn nhìn thấy tin và ứng viên của toàn chuỗi.

### Nên mở theo thứ tự nào

1. **Học viên và báo cáo** trước — ít rủi ro, giảm việc cho bạn nhiều nhất. Điểm danh của lớp chi nhánh được xem mặc định, không phụ thuộc quyền Báo cáo.
2. **Nhân sự, tuyển dụng và MoovPass** khi chi nhánh đã chạy ổn định vài kỳ.
3. **Cấp chứng chỉ** trước; chỉ mở thêm **Quản lý mẫu chứng chỉ** nếu chi nhánh được phép tự thiết kế credential riêng.
4. **Tài khoản ngân hàng** sau cùng. Chi nhánh chỉ gửi đề xuất; tài khoản mới chỉ nhận tiền sau khi trung tâm gốc duyệt.
5. **Chuẩn bị dữ liệu lương** nếu cần: chi nhánh chỉ đề xuất phụ cấp, thưởng, hoa hồng hoặc khoản trừ. Trung tâm gốc vẫn tạo kỳ, duyệt và chi.', '/admin/partners', 'Mở cấu hình chi nhánh', 300),
    ('shared-resources-people-across-chain', 1, 1, 'teachers-and-students-belong-to-chain', 'Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh', 'ARTICLE', '## Một người, một hồ sơ

Hồ sơ giáo viên và học viên nằm ở **trung tâm gốc**. Chi nhánh lấy từ pool đó ra để phân công vào lớp và ghi danh, chứ không tạo hồ sơ riêng.

Hệ quả quan trọng: một giáo viên dạy ở ba chi nhánh vẫn chỉ có một hồ sơ. Tạo trùng thành ba thì lịch dạy tách làm ba mảnh, và bạn không còn nhìn được tổng tải của họ để tránh xếp trùng giờ.

### Học viên chuyển cơ sở

Không cần tạo lại. Học viên vẫn là một hồ sơ, chỉ ghi danh sang lớp của chi nhánh mới. Toàn bộ lịch sử điểm danh, báo cáo và chứng chỉ đi theo hồ sơ đó.

### Hạn mức tính trên toàn chuỗi

- Học viên và giáo viên đều giới hạn theo gói cước, tính cho cả chuỗi chứ không phải từng chi nhánh.
- Học viên chỉ đếm người **đang theo học**. Người đã kết thúc khoá không chiếm chỗ — nên dọn trạng thái cuối kỳ là việc có ích thật, không phải thủ tục.

### Nhập học viên hàng loạt

Có luồng nhập từ Excel theo hai bước: tải file lên xem trước, kiểm dòng nào tạo mới dòng nào trùng, rồi mới xác nhận ghi.

Hệ thống nhận biết trùng như sau:

- **Phụ huynh** gom theo *email*.
- **Học viên** gom theo *tên + ngày sinh + phụ huynh*.

Vì phụ huynh gom theo email, đó là cột quan trọng nhất trong file. Bỏ trống thì mỗi dòng thành một phụ huynh riêng, và sau này họ phải đăng nhập nhiều tài khoản để xem các con.', '/admin/teachers', 'Mở màn Giáo viên', 300),
    ('shared-resources-people-across-chain', 1, 2, 'six-staff-roles', 'Sáu vai trò nhân viên, chọn cái nào', 'ARTICLE', '## Chọn theo việc họ làm, không theo chức danh trên danh thiếp

- **Lễ tân** — học viên, đăng ký, MoovPass. Vai trò dùng nhiều nhất.
- **Học vụ** — chương trình, khoá học, lớp, bài học.
- **Kinh doanh** — phễu tuyển sinh, chăm sóc khách quan tâm.
- **Kế toán** — hoá đơn học phí và lịch sử mua gói.
- **Nhân sự** — tin tuyển dụng, hồ sơ ứng viên, phỏng vấn.
- **Nhân viên quét cổng** — chỉ quét MoovPass tại điểm vào.

### Nguyên tắc

Cấp vai trò hẹp nhất đủ làm việc. Đừng đưa tài khoản chủ trung tâm cho nhân viên cho tiện — khi cần truy vết ai sửa gì, quyền rộng làm mất luôn manh mối.

### Nhân viên không cần tài khoản

Tạo được hồ sơ nhân viên mà không cấp tài khoản đăng nhập, dùng cho người chỉ cần xuất hiện trong danh sách và phân công. Cấp tài khoản sau lúc nào cũng được.

### Nhân sự cũng neo ở trung tâm gốc

Giống giáo viên và học viên. Chi nhánh chỉ tự quản nhân sự khi bạn đã bật uỷ quyền mảng đó cho họ.

### Hạn mức

Số nhân viên giới hạn theo gói, tính trên toàn chuỗi. Hết hạn mức thì nâng gói, không có cách tạo thêm.', '/admin/staff', 'Mở màn Nhân viên', 300),
    ('shared-resources-people-across-chain', 2, 1, 'recruiting-via-moovpark-channel', 'Tuyển dụng qua kênh tuyển dụng MoovPark', 'ARTICLE', '## Đăng tin và theo dõi ứng viên trong cùng một chỗ

Tin tuyển dụng của bạn xuất hiện trên kênh tuyển dụng chung của MoovPark, nơi người tìm việc trong ngành giáo dục đã ở sẵn. Ứng viên nộp hồ sơ thì hồ sơ về thẳng trang quản trị, không lẫn vào hộp thư cá nhân.

### Luồng chuẩn

1. Đăng tin, mô tả rõ cơ sở làm việc và khung giờ — hai thứ ứng viên lọc đầu tiên.
2. Hồ sơ về, đánh dấu đã xem để đồng nghiệp không xử lý trùng.
3. Chuyển ứng viên qua các bước, hẹn phỏng vấn ngay trong hệ thống.
4. Nhận việc thì tạo hồ sơ giáo viên hoặc nhân viên tương ứng.

### Giới hạn cần biết

Số tin đăng cùng lúc có trần, và số tin gắn nhãn gấp còn ít hơn. Đây là chặn cố ý để nhãn gấp còn giữ được ý nghĩa — gắn cho mọi tin thì ứng viên ngừng để ý.

### Ai nên làm

Cấp vai trò **Nhân sự** cho người phụ trách. Vai trò đó đủ để đăng tin và xử lý hồ sơ mà không đụng tới lớp học, học phí.

Nếu uỷ quyền Tuyển dụng cho một chi nhánh, tin do chi nhánh đăng neo vào chính chi nhánh đó. Chi nhánh chỉ xử lý tin, ứng viên và lịch phỏng vấn của mình; trung tâm gốc nhìn thấy toàn bộ tin của root và các chi nhánh. Hạn mức tin tuyển dụng vẫn tính chung trên toàn chuỗi.

Khi chi nhánh bấm nhận việc, hồ sơ nhân sự mới cũng neo vào chi nhánh. Chi nhánh **không được cấp vai trò Kế toán** qua luồng tuyển dụng; quyền tài chính này chỉ chủ trung tâm gốc quyết định.

Tuyển dụng phụ thuộc gói cước, gói Trial chưa mở.', '/admin/recruitment', 'Mở màn Tuyển dụng', 240),
    ('shared-resources-people-across-chain', 2, 2, 'self-authored-training-materials', 'Tự soạn tài liệu đào tạo cho nhân sự', 'ARTICLE', '## Khoá học của riêng trung tâm bạn

Ngoài các khoá do MoovPark biên soạn, bạn tự tạo được khoá đào tạo nội bộ: quy trình đón khách, kịch bản tư vấn, nội quy lớp. Khoá loại này **chỉ nhân sự trong trung tâm bạn nhìn thấy** — không lên catalog chung và trung tâm khác không đọc được.

Đây là công cụ hữu ích nhất khi bạn mở chi nhánh mới: viết một lần, mọi cơ sở học cùng một quy trình, thay vì mỗi nơi truyền miệng một kiểu.

### Cách dùng

1. Tạo khoá, đặt *Mức truy cập* phù hợp: để **Mở** cho nội quy chung, chọn **Giới hạn** khi tài liệu chỉ dành cho một vai trò.
2. Thêm chương và bài. Bài có thể là bài viết, video, PDF hoặc ảnh — tải file lên trực tiếp.
3. Bật Xuất bản. Nhân sự vào Academy bằng chính tài khoản MoovPark của họ.

### Giới hạn

Khoá nội bộ không có bài kiểm tra và không đánh dấu bắt buộc được — cổng đào tạo bắt buộc chỉ áp cho khoá của MoovPark. Tính năng này phụ thuộc gói cước, gói Trial chưa mở.', '/admin/academy-tenant', 'Mở Academy nội bộ', 180),
    ('attendance-and-moovpass-chainwide', 1, 1, 'where-attendance-numbers-come-from', 'Số điểm danh hình thành từ đâu', 'ARTICLE', '## Ba nguồn ghi, một bảng số

Bản ghi điểm danh gắn với **buổi học** của lớp, không phải với ngày — cùng ngày mà lớp có hai ca thì đó là hai buổi tách biệt.

Mỗi bản ghi có lưu *nguồn*:

- Giáo viên ghi trên ứng dụng.
- Nhân viên chi nhánh ghi trên trang quản trị.
- Sinh ra từ lượt quét MoovPass ở cổng.

Khi số liệu trông lạ, cột nguồn là chỗ đầu tiên nên nhìn — nó thường chỉ thẳng ra chi nhánh nào đang không nhập liệu.

### Phụ huynh thấy gì

Phụ huynh xem được lịch sử điểm danh của con trong ứng dụng gần như ngay sau khi ghi. Vì vậy phải nhắc chi nhánh: điểm danh không phải bản nháp, ghi nhầm rồi sửa thì phụ huynh đã kịp thấy bản nhầm.

### Sửa muộn

Buổi đã qua vẫn sửa được, và mọi báo cáo tính lại theo số mới. Nếu đã chốt học phí theo số buổi vắng của tháng thì sửa xong phải đối chiếu lại hoá đơn.', '/admin/attendance', 'Mở màn Điểm danh', 240),
    ('attendance-and-moovpass-chainwide', 1, 2, 'four-attendance-report-tabs', 'Bốn tab báo cáo điểm danh', 'ARTICLE', '## Bốn tab trả lời bốn câu hỏi khác nhau

- **Tổng quan** — tỉ lệ đi học toàn chuỗi theo kỳ. Trả lời "tháng này có tệ hơn tháng trước không".
- **Theo lớp** — lớp nào thấp bất thường. Thường lộ ra vấn đề giáo viên hoặc khung giờ xấu.
- **Theo học viên** — ai vắng nhiều. Đây là danh sách cần gọi điện, không phải danh sách để trách.
- **Theo buổi** — soát từng buổi cụ thể, dùng khi phụ huynh khiếu nại một ngày nhất định.

### Phạm vi dữ liệu

Bạn thấy trung tâm gốc cộng toàn bộ chi nhánh. Chi nhánh chỉ thấy phần của họ. Phạm vi lấy từ tài khoản đăng nhập, không phải từ bộ lọc — nên không lọc để xem chéo sang trung tâm khác được.

### Số liệu lệch một ngày

Ngày tính theo múi giờ quốc gia bạn khai cho trung tâm. Buổi tối muộn rất dễ rơi sang ngày kế tiếp trên báo cáo. Kiểm tra quốc gia trong Cài đặt trước khi báo lỗi.

### Dùng số này để làm gì

Đọc cùng với doanh thu của chính chi nhánh đó. Doanh thu giữ nguyên mà tỉ lệ đi học tụt là dấu hiệu sớm nhất của việc sắp mất học viên ở kỳ sau.', '/admin/attendance', 'Mở báo cáo Điểm danh', 300),
    ('attendance-and-moovpass-chainwide', 2, 1, 'where-moovpass-credits-come-from', 'Lượt MoovPass đến từ đâu', 'ARTICLE', '## Không nhập tay được

MoovPass là thẻ ra vào theo **lượt**. Số lượt bằng đúng *số buổi* của lớp, cấp cho học viên tại thời điểm chi nhánh xác nhận đăng ký.

Hệ quả bạn cần nắm để giải thích cho chi nhánh:

- Muốn học viên có thêm lượt thì phải đi từ đăng ký, không phải sửa thẻ.
- Sửa số buổi của lớp sau khi đã xác nhận cũng không cấp bù cho người đăng ký trước đó.

### Hạn dùng

Thẻ tính hạn từ **lần quét đầu tiên**, không phải từ ngày cấp. Học viên đóng tiền sớm rồi nghỉ hè hai tháng vẫn không mất hạn.

### Trung tâm dùng MoovPass để làm gì

- Đối chiếu giờ học viên thật sự vào cơ sở với điểm danh của giáo viên.
- Chốt số buổi đã dùng khi phụ huynh thắc mắc học phí.

MoovPass phụ thuộc gói cước, gói Trial chưa mở.', '/admin/moovpass', 'Mở màn MoovPass', 240),
    ('attendance-and-moovpass-chainwide', 2, 2, 'three-common-gate-scan-issues', 'Ba sự cố quét cổng hay gặp', 'ARTICLE', '## Ba lỗi chiếm gần hết số ca

### 1. Quét không nhận, học viên nói đã đóng tiền

Kiểm tra chi nhánh đã **xác nhận** đăng ký chưa. Chưa xác nhận thì chưa có lượt nào được cấp, quét bao nhiêu lần cũng không nhận. Đây là nguyên nhân của phần lớn ca báo lỗi.

### 2. Hết lượt giữa kỳ

Thường do lớp khai thiếu số buổi lúc tạo. Sửa lớp không cấp bù được cho người đã đăng ký — phải xử lý ở phía đăng ký của từng học viên.

### 3. Số lượt quét hôm nay không khớp sĩ số

Đếm theo ngày dùng múi giờ quốc gia của trung tâm. Ca học kết thúc quanh nửa đêm dễ rơi sang ngày kế tiếp trên báo cáo, dù thực tế vẫn là buổi hôm trước.

### Nhân viên trực cổng

Không cần cấp tài khoản quản trị cho người trực cổng. Có vai trò nhân viên riêng chỉ làm đúng việc quét — cấp vai trò đó thay vì cấp quyền rộng cho tiện.', '/admin/moovpass', 'Xem lịch sử quét', 240),
    ('finance-and-subscription', 1, 1, 'chain-bank-accounts', 'Tài khoản ngân hàng của chuỗi', 'ARTICLE', '## Khai trước, chi nhánh mới thu được

Chi nhánh không xác nhận được đăng ký nào nếu chưa có tài khoản nhận tiền. Tài khoản do bạn khai ở trung tâm gốc — nên đây là việc phải làm ngay ngày đầu, trước cả khi chi nhánh mở lớp.

### Vì sao xác nhận bắt buộc kèm chứng từ

Xác nhận đăng ký vừa ghi nhận doanh thu vừa cấp lượt vào cổng cho học viên. Một thao tác tạo ra hai hệ quả thật thì phải có bằng chứng đi kèm, nếu không ba tháng sau không ai dựng lại được chuyện đã xảy ra. Vì vậy chi nhánh phải đính ảnh chuyển khoản hoặc phiếu thu mới xác nhận được.

### Chi nhánh khai tài khoản riêng

Được, nếu bạn đã bật uỷ quyền mảng này. Chưa khai riêng thì họ tự dùng tài khoản của trung tâm gốc. Khi một chi nhánh bắt đầu tự hạch toán, khai riêng cho họ — không thì tiền của mọi cơ sở dồn về một tài khoản và bạn mất đường đối chiếu.

Thay đổi do chi nhánh gửi **không có hiệu lực ngay**. Trung tâm gốc phải duyệt thì danh sách tài khoản nhận tiền mới được thay thế; nếu từ chối, hệ thống giữ nguyên danh sách đang hoạt động. Cơ chế này tránh việc chi nhánh tự đổi nơi nhận học phí mà chủ chuỗi không biết.

### Gói Trial

Gói Trial hiện có tối đa **1 tài khoản ngân hàng** cho toàn bộ tenant root. Đây là hạn mức đủ để thử luồng thu tiền; muốn nhiều tài khoản hơn thì phải dùng gói có hạn mức phù hợp.', '/admin/bank-accounts', 'Mở màn Tài khoản ngân hàng', 240),
    ('finance-and-subscription', 1, 2, 'two-types-of-invoices', 'Hai loại hoá đơn, đừng đọc nhầm', 'ARTICLE', '## Hai dòng tiền ngược chiều

- **Hoá đơn học phí** — phụ huynh trả tiền cho bạn. Sinh ra khi chi nhánh xác nhận đăng ký.
- **Hoá đơn gói cước** — bạn trả tiền cho MoovPark. Sinh ra khi mua hoặc gia hạn gói.

Cả hai đều nằm trong khu vực hoá đơn nhưng chảy ngược chiều nhau. Cộng gộp là ra báo cáo sai.

### Cần hoá đơn VAT cho gói cước

Gửi yêu cầu ngay trong trang quản trị, ở phần lịch sử mua gói. Không cần gọi điện hay gửi email — yêu cầu gửi trong hệ thống có dấu vết và kế toán MoovPark xử lý theo đó.

### Cấp quyền cho kế toán

Cấp vai trò **Kế toán** cho người phụ trách thay vì đưa tài khoản chủ trung tâm. Vai trò đó xem được hoá đơn mà không đụng tới nhân sự và chi nhánh.', '/admin/invoices', 'Mở màn Hoá đơn', 240),
    ('finance-and-subscription', 1, 3, 'branch-payroll-preparation-and-root-approval', 'Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi', 'ARTICLE', '## Tách người biết biến động khỏi người có quyền chi tiền

Chi nhánh là nơi biết ai có phụ cấp, thưởng, hoa hồng hoặc khoản trừ trong tháng. Trung tâm gốc là nơi giữ hợp đồng lương, tạo kỳ lương, duyệt và chi. Vì vậy hệ thống tách thành hai bước thay vì cấp toàn bộ quyền Bảng lương cho chi nhánh.

### Chi nhánh được làm gì

Sau khi được bật **Chuẩn bị dữ liệu lương chi nhánh**, chủ chi nhánh vào `/admin/payroll-prepare` và gửi đề xuất cho đúng nhân viên thuộc chi nhánh mình:

- Phụ cấp.
- Hoa hồng.
- Thưởng.
- Khoản trừ.
- Điều chỉnh.

Chi nhánh không xem hoặc sửa lương cứng, không tạo kỳ lương, không khoá kỳ và không đánh dấu đã chi.

### Trung tâm gốc duyệt thế nào

1. Tạo kỳ lương ở trạng thái Nháp cho đúng tháng.
2. Đọc danh sách đề xuất của các chi nhánh.
3. Duyệt hoặc từ chối từng dòng. Dòng được duyệt mới đi vào kỳ lương.
4. Soát tổng, khoá kỳ, duyệt chi và cuối cùng đánh dấu đã chi.

Nếu kỳ chưa được tạo hoặc đã rời trạng thái Nháp, đề xuất không thể được duyệt vào kỳ đó. Quy tắc này tránh thay đổi số tiền sau khi bảng lương đã khoá.

### Ai được thao tác

Chỉ **chủ chi nhánh** gửi đề xuất. Ở root, chủ trung tâm hoặc Kế toán xử lý dữ liệu thường ngày; thao tác duyệt chi và đánh dấu đã chi vẫn chỉ dành cho chủ trung tâm.', '/admin/payroll', 'Mở màn Bảng lương', 300),
    ('finance-and-subscription', 2, 1, 'reading-chainwide-revenue', 'Đọc doanh thu toàn chuỗi', 'ARTICLE', '## Doanh thu vào sổ lúc nào

Ghi nhận tại thời điểm **xác nhận đăng ký**, không phải lúc phụ huynh chuyển khoản và cũng không phải lúc học viên học xong. Nếu con số tháng này thấp bất thường, việc đầu tiên là hỏi chi nhánh xem có đăng ký nào đã thu tiền mà quên xác nhận không.

### Đọc theo chiều nào

- **Theo chi nhánh** — nơi nào đang gánh doanh thu, nơi nào chỉ tốn chi phí. Đây là chiều quan trọng nhất với chủ chuỗi.
- **Theo chương trình** — sản phẩm nào bán được, để quyết định mở rộng hay dừng.
- **Theo kỳ** — so với kỳ trước, đọc kèm tỉ lệ đi học mới ra bức tranh thật.

### Số trên báo cáo lệch với số trong tài khoản ngân hàng

Bình thường, vì báo cáo tính theo xác nhận còn ngân hàng tính theo tiền về. Chênh lệch *kéo dài* mới là dấu hiệu có đăng ký xác nhận khống hoặc thu tiền chưa ghi nhận — lúc đó soát theo từng chi nhánh.', '/admin/revenue', 'Mở màn Doanh thu', 240),
    ('finance-and-subscription', 2, 2, 'limits-and-upgrades', 'Hạn mức, nâng gói và giới thiệu đối tác', 'ARTICLE', '*Phần này không áp dụng cho trung tâm dùng gói Hyper License — gói đó được cấp phát và không tự mua.*

## Hạn mức chặn thật, không phải cảnh báo

Gói cước giới hạn số học viên, giáo viên, nhân viên và số chi nhánh — tất cả tính trên **toàn chuỗi**. Chạm trần là hệ thống không cho tạo thêm, không phải nhắc rồi vẫn qua. Nên theo dõi trước, đừng để phát hiện lúc đang nhập danh sách đầu kỳ.

### Học viên tính thế nào

Chỉ đếm học viên *đang theo học*. Người đã kết thúc khoá không chiếm chỗ.

### Ba cách nới

- **Mua thêm suất học viên** — cộng theo khối, mua lúc nào cũng được, không cần đợi chu kỳ.
- **Mua thêm suất chi nhánh** — khi mở thêm cơ sở.
- **Nâng gói** — khi cần mở tính năng, chứ không chỉ cần thêm chỗ.

### Tính năng khoá theo gói

Gói Trial chưa mở: MoovPass, sự kiện, banner, thông báo, chứng chỉ, tuyển dụng và Academy nội bộ. Trial có tối đa 1 tài khoản ngân hàng. Thấy trang báo cần nâng cấp hoặc chạm hạn mức thì đó là giới hạn gói, không phải lỗi.

### Trả theo năm

Gói năm rẻ hơn gói tháng, và suất mở rộng mua kèm gói năm cũng theo mức chiết khấu của năm.', '/admin/subscription', 'Mở màn Gói cước', 300),
    ('admissions-and-communications', 1, 1, 'inbox-where-every-request-lands', 'Inbox: nơi mọi yêu cầu đổ về', 'ARTICLE', '## Một hộp thư, ba nguồn

Mọi thứ khách gửi từ trang công khai đều rơi về Inbox, gom làm ba loại:

- **Yêu cầu tư vấn** — khách để lại thông tin qua form đăng ký quan tâm.
- **Đơn hàng khách vãng lai** — người chưa có tài khoản vẫn đặt được.
- **Đăng ký sự kiện** — khách ghi danh cho sự kiện trung tâm mở.

Gom một chỗ vì cùng một người xử lý và cùng một nhịp: đọc, gọi, ghi kết quả.

### Việc quan trọng nhất là ghi lại đã gọi

Danh sách chỉ có ích khi trạng thái được cập nhật. Không ghi thì hôm sau người khác gọi lại lần nữa, còn khách thật sự cần gọi thì rơi mất. Đây là lỗi vận hành phổ biến nhất ở mảng này, không phải lỗi phần mềm.

### Ai nên xử lý

Cấp vai trò **Kinh doanh** cho người phụ trách phễu, hoặc **Lễ tân** nếu trung tâm nhỏ và một người ôm cả hai.', '/admin/inbox', 'Mở Inbox', 240),
    ('admissions-and-communications', 1, 2, 'banner-and-moov-ai', 'Banner và trợ lý Moov AI', 'ARTICLE', '## Banner

Banner hiển thị trong ứng dụng của phụ huynh, dùng để đẩy chương trình đang tuyển sinh hoặc thông báo lớn. Đây là kênh vào thẳng màn hình người đang là khách hàng của bạn, nên đừng dùng cho tin vụn — thấy nhiều quá thì người ta ngừng nhìn.

## Moov AI trả lời thay bạn ngoài giờ

Trợ lý AI trả lời câu hỏi của khách dựa trên thông tin trung tâm bạn đã khai: chương trình, học phí, cơ sở, câu hỏi thường gặp. Khai càng đủ thì càng ít câu bị trả lời sai.

### Hai việc nên làm

1. **Đặt câu hỏi gợi ý** — tối đa 5 câu, hiện sẵn cho khách bấm. Chọn đúng 5 câu khách hay hỏi nhất thì tỉ lệ khách mở lời tăng rõ.
2. **Đọc lịch sử chat** — mỗi tuần lướt một lượt. Câu nào AI trả lời sai hoặc không biết thì bổ sung vào phần thông tin trung tâm; đó là cách duy nhất nó khá lên.

Banner phụ thuộc gói cước, gói Trial chưa mở.', '/admin/ai-assistant', 'Mở Moov AI', 240),
    ('admissions-and-communications', 2, 1, 'sending-notifications-to-the-right-people', 'Gửi thông báo đúng người', 'ARTICLE', '## Nhắm hẹp, đừng gửi tràn

Thông báo nhắm được theo lớp và theo chi nhánh. Gửi cho toàn bộ phụ huynh của cả chuỗi một tin chỉ liên quan tới hai lớp là cách nhanh nhất để lần sau không ai đọc nữa.

### Tin đi tới đâu

Người nhận thấy tin trong ứng dụng, và nhận thêm thông báo đẩy trên điện thoại nếu chưa tắt. Chấm đỏ chưa đọc tự hết khi họ mở tin.

### Chi nhánh gửi tin

Chi nhánh chỉ gửi được cho các lớp của chính mình, kể cả khi bạn đã uỷ quyền mảng thông báo. Chặn cố ý, để tin của một cơ sở không tràn sang cơ sở khác.

### Trước khi bấm gửi

- Đọc lại tiêu đề — đó là phần duy nhất chắc chắn được nhìn thấy.
- Kiểm tra danh sách lớp đã chọn.
- Tin đã gửi thì không thu hồi được.

Thông báo phụ thuộc gói cước, gói Trial chưa mở.', '/admin/notifications', 'Mở màn Thông báo', 240),
    ('reports-certificates-and-reviews', 1, 1, 'building-the-report-template', 'Dựng mẫu báo cáo học tập', 'ARTICLE', '## Mẫu là của trung tâm, nội dung là của giáo viên

Bạn dựng **mẫu** một lần: các phần đánh giá, tiêu chí trong từng phần, logo và màu của trung tâm. Giáo viên ở mọi chi nhánh chỉ việc điền theo mẫu đó cho từng học viên.

Tách như vậy để mọi báo cáo phát ra trông như của cùng một thương hiệu, thay vì mỗi cơ sở một kiểu trình bày.

### Đặt tiêu chí thế nào cho dùng được

- Tiêu chí phải quan sát được trong lớp. "Chăm chỉ" thì mỗi người chấm một kiểu; "hoàn thành bài tập về nhà" thì ai chấm cũng ra như nhau.
- Đừng quá 8–10 tiêu chí. Dài hơn thì giáo viên chấm cho xong, và phụ huynh cũng không đọc hết.
- Chừa một phần nhận xét tự do — đó là phần phụ huynh đọc kỹ nhất.

### Phụ huynh nhận báo cáo ra sao

Xem ngay trong ứng dụng và tải được bản PDF. Bản PDF dựng từ chính mẫu của bạn, nên logo hay màu sai ở mẫu là sai trên mọi bản đã phát ở mọi chi nhánh.', '/admin/reports', 'Mở màn Báo cáo', 300),
    ('reports-certificates-and-reviews', 1, 2, 'course-completion-certificate', 'Chứng chỉ cuối khoá', 'ARTICLE', '## Dựng mẫu một lần, cấp hàng loạt

Chứng chỉ dùng mẫu riêng của trung tâm: nền, logo, chữ ký, con dấu. Hệ thống tự điền tên học viên, tên lớp, tên khoá và ngày cấp rồi xuất PDF.

Vì phần biến động do hệ thống điền, đừng thiết kế mẫu có sẵn tên ai trong ảnh nền — mỗi lần đổi người lại phải làm lại ảnh.

### Chứng chỉ là credential của trung tâm

Mẫu neo ở trung tâm gốc, không phải ở từng chi nhánh. Logo, chữ ký giám đốc và con dấu là của thương hiệu chung — nên bạn dựng một mẫu, cả chuỗi dùng.

Quyền của chi nhánh được tách làm hai:

- **Cấp chứng chỉ** — cấp hoặc thu hồi chứng chỉ cho học viên/lớp thuộc phạm vi chi nhánh.
- **Quản lý mẫu chứng chỉ** — tạo, sửa hoặc xoá mẫu riêng của chi nhánh.

Nên chỉ cấp quyền thứ nhất trong vận hành thường ngày. Chỉ mở quyền quản lý mẫu khi chi nhánh thực sự được phép tự thiết kế credential; nếu không, họ vẫn đọc và dùng mẫu do root cung cấp nhưng không sửa được mẫu.

### Kiểm tra trước khi cấp hàng loạt

1. Xuất thử một bản cho học viên có tên dài và có dấu.
2. Nhìn xem tên có tràn khung không, dấu tiếng Việt có bị cắt không.
3. Chỉnh mẫu rồi mới cấp cho cả lớp.

### Phụ huynh lấy ở đâu

Trong ứng dụng, tải PDF trực tiếp. Không cần bạn gửi file qua tin nhắn.

Chứng chỉ phụ thuộc gói cước, gói Trial chưa mở.', '/admin/certificates', 'Mở màn Chứng chỉ', 240),
    ('reports-certificates-and-reviews', 2, 1, 'reading-reviews-and-feedback', 'Đọc đánh giá và phản hồi', 'ARTICLE', '## Đánh giá là dữ liệu vận hành, không phải bảng điểm thi đua

Đọc đánh giá cùng với tỉ lệ đi học của cùng lớp đó. Lớp điểm thấp mà tỉ lệ vắng cũng cao thì vấn đề gần như chắc chắn nằm ở lớp, không phải ở một phụ huynh khó tính.

### Nhịp nên duy trì

- Mỗi tuần lướt đánh giá mới của cả chuỗi.
- Đánh giá thấp thì yêu cầu chi nhánh gọi lại trong 48 giờ — gọi muộn thì phụ huynh đã kể cho người khác nghe rồi.
- Ý kiến lặp lại ở *nhiều chi nhánh khác nhau* thì đó là vấn đề quy trình của cả chuỗi, không phải chuyện của một giáo viên. Sửa bằng tài liệu đào tạo nội bộ, không sửa bằng nhắc nhở từng người.

### Đánh giá tốt cũng có việc để làm

Đánh giá tốt là nguồn nội dung cho tư vấn và truyền thông. Hỏi phụ huynh một câu xem có đồng ý cho trích dẫn không, rồi dùng lại.', '/admin/reviews', 'Mở màn Đánh giá', 180);

INSERT INTO academy_lessons AS existing (
    module_id, slug, title, title_i18n, lesson_type, content_html, content_html_i18n,
    video_url, attachment_id, practice_path, practice_label, practice_label_i18n,
    duration_sec, is_free_preview, sort_order, created_at, updated_at
)
SELECT module.id, seed.slug, seed.title, jsonb_build_object('vi', seed.title)::text,
       seed.lesson_type, seed.content_html, jsonb_build_object('vi', seed.content_html)::text,
       NULL, NULL, seed.practice_path, seed.practice_label,
       CASE WHEN seed.practice_label IS NULL THEN NULL ELSE jsonb_build_object('vi', seed.practice_label)::text END,
       seed.duration_sec, FALSE, seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _academy_seed_lessons seed
JOIN academy_courses course ON course.slug = seed.course_slug
JOIN academy_modules module ON module.id = (
    SELECT candidate.id FROM academy_modules candidate
    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order
    ORDER BY candidate.id LIMIT 1
)
ON CONFLICT (module_id, slug) DO UPDATE SET
    title = EXCLUDED.title,
    title_i18n = (pg_temp.academy_safe_jsonb(existing.title_i18n) || jsonb_build_object('vi', EXCLUDED.title))::text,
    lesson_type = EXCLUDED.lesson_type, content_html = EXCLUDED.content_html,
    content_html_i18n = (pg_temp.academy_safe_jsonb(existing.content_html_i18n) || jsonb_build_object('vi', EXCLUDED.content_html))::text,
    practice_path = EXCLUDED.practice_path, practice_label = EXCLUDED.practice_label,
    practice_label_i18n = CASE WHEN EXCLUDED.practice_label IS NULL THEN existing.practice_label_i18n
        ELSE (pg_temp.academy_safe_jsonb(existing.practice_label_i18n) || jsonb_build_object('vi', EXCLUDED.practice_label))::text END,
    duration_sec = EXCLUDED.duration_sec, sort_order = EXCLUDED.sort_order, updated_at = CURRENT_TIMESTAMP;

INSERT INTO academy_quizzes AS existing (lesson_id, course_id, pass_score, max_attempts, created_at, updated_at)
SELECT NULL, course.id, 70, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM academy_courses course
JOIN _academy_seed_courses seed ON seed.slug = course.slug
ON CONFLICT (course_id) DO UPDATE SET
    lesson_id = NULL, pass_score = 70, max_attempts = 0, updated_at = CURRENT_TIMESTAMP;

CREATE TEMP TABLE _academy_seed_questions (
    course_slug TEXT NOT NULL, sort_order INTEGER NOT NULL, question TEXT NOT NULL,
    options_json JSONB NOT NULL, explanation TEXT, options_i18n JSONB NOT NULL
) ON COMMIT DROP;
INSERT INTO _academy_seed_questions (course_slug, sort_order, question, options_json, explanation, options_i18n) VALUES
    ('chain-model-center-and-branches', 1, 'Vì sao tài khoản chủ trung tâm không có menu Lớp học?', '[{"key":"A","text":"Do gói cước chưa mở tính năng đó","correct":false},{"key":"B","text":"Do thiết kế — việc mở lớp thuộc về chi nhánh","correct":true},{"key":"C","text":"Do chưa có chi nhánh nào được tạo","correct":false},{"key":"D","text":"Do cần cấp thêm quyền cho tài khoản","correct":false}]'::jsonb, 'Chủ trung tâm quản trị chuỗi, chi nhánh vận hành dạy học. Không phải thiếu quyền và cũng không nâng gói để có được.', '{"option.A":{"vi":"Do gói cước chưa mở tính năng đó"},"option.B":{"vi":"Do thiết kế — việc mở lớp thuộc về chi nhánh"},"option.C":{"vi":"Do chưa có chi nhánh nào được tạo"},"option.D":{"vi":"Do cần cấp thêm quyền cho tài khoản"}}'::jsonb),
    ('chain-model-center-and-branches', 2, 'Việc nào sau đây không thuộc trung tâm?', '[{"key":"A","text":"Mở chi nhánh và cấp tài khoản quản lý","correct":false},{"key":"B","text":"Khai tài khoản ngân hàng nhận tiền","correct":false},{"key":"C","text":"Xếp lịch học trong tuần cho một lớp","correct":true},{"key":"D","text":"Mua gói cước và theo dõi hạn mức","correct":false}]'::jsonb, 'Xếp lịch nằm trong nhóm vận hành lớp, thuộc chi nhánh.', '{"option.A":{"vi":"Mở chi nhánh và cấp tài khoản quản lý"},"option.B":{"vi":"Khai tài khoản ngân hàng nhận tiền"},"option.C":{"vi":"Xếp lịch học trong tuần cho một lớp"},"option.D":{"vi":"Mua gói cước và theo dõi hạn mức"}}'::jsonb),
    ('chain-model-center-and-branches', 3, 'Trung tâm chỉ có duy nhất một cơ sở thì nên làm gì?', '[{"key":"A","text":"Không cần tạo chi nhánh, vận hành thẳng ở tài khoản trung tâm","correct":false},{"key":"B","text":"Vẫn tạo một chi nhánh rồi vận hành trong đó","correct":true},{"key":"C","text":"Chờ tới khi mở cơ sở thứ hai mới tạo chi nhánh","correct":false},{"key":"D","text":"Liên hệ MoovPark để bật chế độ một cơ sở","correct":false}]'::jsonb, 'Chuỗi một điểm vẫn là chuỗi. Tạo muộn thì dữ liệu đã phát sinh phải chuyển sang.', '{"option.A":{"vi":"Không cần tạo chi nhánh, vận hành thẳng ở tài khoản trung tâm"},"option.B":{"vi":"Vẫn tạo một chi nhánh rồi vận hành trong đó"},"option.C":{"vi":"Chờ tới khi mở cơ sở thứ hai mới tạo chi nhánh"},"option.D":{"vi":"Liên hệ MoovPark để bật chế độ một cơ sở"}}'::jsonb),
    ('chain-model-center-and-branches', 4, 'Vừa tạo xong một chi nhánh, bước bắt buộc kế tiếp là gì?', '[{"key":"A","text":"Bật hết mọi mục uỷ quyền cho chi nhánh","correct":false},{"key":"B","text":"Cấp tài khoản quản lý cho chi nhánh đó","correct":true},{"key":"C","text":"Tạo ngay lớp học đầu tiên giúp họ","correct":false},{"key":"D","text":"Khai tài khoản ngân hàng riêng cho chi nhánh","correct":false}]'::jsonb, 'Thiếu bước này thì chi nhánh có tên trên danh sách nhưng không ai vào được để mở lớp.', '{"option.A":{"vi":"Bật hết mọi mục uỷ quyền cho chi nhánh"},"option.B":{"vi":"Cấp tài khoản quản lý cho chi nhánh đó"},"option.C":{"vi":"Tạo ngay lớp học đầu tiên giúp họ"},"option.D":{"vi":"Khai tài khoản ngân hàng riêng cho chi nhánh"}}'::jsonb),
    ('chain-model-center-and-branches', 5, 'Chi nhánh chưa khai tài khoản ngân hàng riêng thì điều gì xảy ra?', '[{"key":"A","text":"Chi nhánh không xác nhận được đăng ký nào","correct":false},{"key":"B","text":"Chi nhánh tự dùng tài khoản của trung tâm gốc","correct":true},{"key":"C","text":"Hệ thống báo lỗi cấu hình khi mở lớp","correct":false},{"key":"D","text":"Tiền được giữ lại tới khi khai xong tài khoản","correct":false}]'::jsonb, 'Đây là dự phòng cố ý. Khi chi nhánh bắt đầu tự hạch toán thì mới cần khai riêng.', '{"option.A":{"vi":"Chi nhánh không xác nhận được đăng ký nào"},"option.B":{"vi":"Chi nhánh tự dùng tài khoản của trung tâm gốc"},"option.C":{"vi":"Hệ thống báo lỗi cấu hình khi mở lớp"},"option.D":{"vi":"Tiền được giữ lại tới khi khai xong tài khoản"}}'::jsonb),
    ('chain-model-center-and-branches', 6, 'Chi nhánh đã được uỷ quyền mảng Thông báo thì gửi được cho ai?', '[{"key":"A","text":"Toàn bộ phụ huynh của cả chuỗi","correct":false},{"key":"B","text":"Chỉ các lớp của chính chi nhánh đó","correct":true},{"key":"C","text":"Mọi lớp, trừ lớp của trung tâm gốc","correct":false},{"key":"D","text":"Tuỳ chọn khi soạn từng tin","correct":false}]'::jsonb, 'Chặn cố ý, để tin của một cơ sở không tràn sang cơ sở khác.', '{"option.A":{"vi":"Toàn bộ phụ huynh của cả chuỗi"},"option.B":{"vi":"Chỉ các lớp của chính chi nhánh đó"},"option.C":{"vi":"Mọi lớp, trừ lớp của trung tâm gốc"},"option.D":{"vi":"Tuỳ chọn khi soạn từng tin"}}'::jsonb),
    ('chain-model-center-and-branches', 7, 'Con số hiển thị trên dashboard tài khoản trung tâm là gì?', '[{"key":"A","text":"Chỉ số liệu phát sinh tại trung tâm gốc","correct":false},{"key":"B","text":"Tổng của trung tâm gốc và toàn bộ chi nhánh trực thuộc","correct":true},{"key":"C","text":"Trung bình cộng của các chi nhánh","correct":false},{"key":"D","text":"Số liệu của chi nhánh đang được chọn ở bộ lọc","correct":false}]'::jsonb, 'Phạm vi lấy từ tài khoản đăng nhập, không phải từ bộ lọc trên màn hình.', '{"option.A":{"vi":"Chỉ số liệu phát sinh tại trung tâm gốc"},"option.B":{"vi":"Tổng của trung tâm gốc và toàn bộ chi nhánh trực thuộc"},"option.C":{"vi":"Trung bình cộng của các chi nhánh"},"option.D":{"vi":"Số liệu của chi nhánh đang được chọn ở bộ lọc"}}'::jsonb),
    ('chain-model-center-and-branches', 8, 'Một cơ sở ngừng hoạt động thì nên xử lý thế nào?', '[{"key":"A","text":"Xoá chi nhánh đó cho gọn danh sách","correct":false},{"key":"B","text":"Dừng nhận đăng ký mới, đóng các lớp, giữ nguyên bản ghi","correct":true},{"key":"C","text":"Chuyển toàn bộ dữ liệu sang chi nhánh khác rồi xoá","correct":false},{"key":"D","text":"Để nguyên, không cần làm gì","correct":false}]'::jsonb, 'Lịch sử học phí, điểm danh và học viên neo vào chi nhánh. Xoá là mất đường tra cứu.', '{"option.A":{"vi":"Xoá chi nhánh đó cho gọn danh sách"},"option.B":{"vi":"Dừng nhận đăng ký mới, đóng các lớp, giữ nguyên bản ghi"},"option.C":{"vi":"Chuyển toàn bộ dữ liệu sang chi nhánh khác rồi xoá"},"option.D":{"vi":"Để nguyên, không cần làm gì"}}'::jsonb),
    ('chain-model-center-and-branches', 9, 'Chi nhánh muốn xem điểm danh của lớp mình có cần quyền Quản lý báo cáo không?', '[{"key":"A","text":"Có, vì Điểm danh là một loại báo cáo","correct":false},{"key":"B","text":"Không, Điểm danh mở mặc định và chỉ trả dữ liệu của chính chi nhánh","correct":true},{"key":"C","text":"Chỉ cần khi xem theo học viên","correct":false},{"key":"D","text":"Tuỳ gói cước","correct":false}]'::jsonb, 'Quản lý báo cáo chỉ mở màn Báo cáo. Điểm danh là dữ liệu vận hành lớp và backend cô lập theo branch.', '{"option.A":{"vi":"Có, vì Điểm danh là một loại báo cáo"},"option.B":{"vi":"Không, Điểm danh mở mặc định và chỉ trả dữ liệu của chính chi nhánh"},"option.C":{"vi":"Chỉ cần khi xem theo học viên"},"option.D":{"vi":"Tuỳ gói cước"}}'::jsonb),
    ('chain-model-center-and-branches', 10, 'Chi nhánh gửi thay đổi tài khoản ngân hàng. Khi nào tài khoản mới bắt đầu nhận tiền?', '[{"key":"A","text":"Ngay khi chi nhánh bấm Lưu","correct":false},{"key":"B","text":"Sau 24 giờ","correct":false},{"key":"C","text":"Sau khi trung tâm gốc duyệt","correct":true},{"key":"D","text":"Sau khi kế toán chi nhánh xác nhận","correct":false}]'::jsonb, 'Trong thời gian chờ, thanh toán vẫn dùng danh sách tài khoản đang hoạt động.', '{"option.A":{"vi":"Ngay khi chi nhánh bấm Lưu"},"option.B":{"vi":"Sau 24 giờ"},"option.C":{"vi":"Sau khi trung tâm gốc duyệt"},"option.D":{"vi":"Sau khi kế toán chi nhánh xác nhận"}}'::jsonb),
    ('chain-model-center-and-branches', 11, 'Hai quyền Chứng chỉ nào được tách riêng?', '[{"key":"A","text":"Xem PDF và tải PDF","correct":false},{"key":"B","text":"Cấp/thu hồi chứng chỉ và quản lý mẫu chứng chỉ","correct":true},{"key":"C","text":"Cấp chứng chỉ và quản lý báo cáo","correct":false},{"key":"D","text":"Tạo lớp và quản lý mẫu","correct":false}]'::jsonb, 'Có thể cho branch cấp chứng chỉ mà vẫn giữ quyền thiết kế mẫu ở root.', '{"option.A":{"vi":"Xem PDF và tải PDF"},"option.B":{"vi":"Cấp/thu hồi chứng chỉ và quản lý mẫu chứng chỉ"},"option.C":{"vi":"Cấp chứng chỉ và quản lý báo cáo"},"option.D":{"vi":"Tạo lớp và quản lý mẫu"}}'::jsonb),
    ('chain-model-center-and-branches', 12, 'Quyền Chuẩn bị dữ liệu lương cho phép chi nhánh làm gì?', '[{"key":"A","text":"Sửa lương cứng và đánh dấu đã chi","correct":false},{"key":"B","text":"Tạo kỳ lương và khoá kỳ","correct":false},{"key":"C","text":"Gửi đề xuất phụ cấp, thưởng, hoa hồng, khoản trừ hoặc điều chỉnh","correct":true},{"key":"D","text":"Xem lương của toàn chuỗi","correct":false}]'::jsonb, 'Root vẫn giữ hợp đồng lương, kỳ lương, duyệt và chi tiền.', '{"option.A":{"vi":"Sửa lương cứng và đánh dấu đã chi"},"option.B":{"vi":"Tạo kỳ lương và khoá kỳ"},"option.C":{"vi":"Gửi đề xuất phụ cấp, thưởng, hoa hồng, khoản trừ hoặc điều chỉnh"},"option.D":{"vi":"Xem lương của toàn chuỗi"}}'::jsonb),
    ('shared-resources-people-across-chain', 1, 'Một giáo viên dạy ở ba chi nhánh thì cần bao nhiêu hồ sơ?', '[{"key":"A","text":"Ba hồ sơ, mỗi chi nhánh một","correct":false},{"key":"B","text":"Một hồ sơ duy nhất ở trung tâm gốc","correct":true},{"key":"C","text":"Một hồ sơ gốc cộng bản sao ở mỗi chi nhánh","correct":false},{"key":"D","text":"Tuỳ theo chi nhánh đã được uỷ quyền nhân sự hay chưa","correct":false}]'::jsonb, 'Tạo trùng thì lịch dạy tách mảnh, mất khả năng nhìn tổng tải để tránh xếp trùng giờ.', '{"option.A":{"vi":"Ba hồ sơ, mỗi chi nhánh một"},"option.B":{"vi":"Một hồ sơ duy nhất ở trung tâm gốc"},"option.C":{"vi":"Một hồ sơ gốc cộng bản sao ở mỗi chi nhánh"},"option.D":{"vi":"Tuỳ theo chi nhánh đã được uỷ quyền nhân sự hay chưa"}}'::jsonb),
    ('shared-resources-people-across-chain', 2, 'Học viên chuyển sang học ở cơ sở khác thì làm gì?', '[{"key":"A","text":"Tạo hồ sơ học viên mới tại cơ sở đó","correct":false},{"key":"B","text":"Giữ nguyên hồ sơ, chỉ ghi danh sang lớp của chi nhánh mới","correct":true},{"key":"C","text":"Xoá hồ sơ cũ rồi nhập lại bằng Excel","correct":false},{"key":"D","text":"Yêu cầu MoovPark chuyển dữ liệu","correct":false}]'::jsonb, 'Lịch sử điểm danh, báo cáo và chứng chỉ đi theo hồ sơ, tạo lại là mất hết.', '{"option.A":{"vi":"Tạo hồ sơ học viên mới tại cơ sở đó"},"option.B":{"vi":"Giữ nguyên hồ sơ, chỉ ghi danh sang lớp của chi nhánh mới"},"option.C":{"vi":"Xoá hồ sơ cũ rồi nhập lại bằng Excel"},"option.D":{"vi":"Yêu cầu MoovPark chuyển dữ liệu"}}'::jsonb),
    ('shared-resources-people-across-chain', 3, 'Hạn mức học viên theo gói cước được tính thế nào?', '[{"key":"A","text":"Riêng cho từng chi nhánh","correct":false},{"key":"B","text":"Trên toàn chuỗi, và chỉ đếm học viên đang theo học","correct":true},{"key":"C","text":"Trên toàn chuỗi, đếm mọi học viên từng đăng ký","correct":false},{"key":"D","text":"Theo số lớp đang mở","correct":false}]'::jsonb, 'Người đã kết thúc khoá không chiếm chỗ — nên dọn trạng thái cuối kỳ giải phóng hạn mức thật.', '{"option.A":{"vi":"Riêng cho từng chi nhánh"},"option.B":{"vi":"Trên toàn chuỗi, và chỉ đếm học viên đang theo học"},"option.C":{"vi":"Trên toàn chuỗi, đếm mọi học viên từng đăng ký"},"option.D":{"vi":"Theo số lớp đang mở"}}'::jsonb),
    ('shared-resources-people-across-chain', 4, 'Khi nhập học viên từ Excel, hệ thống gom trùng phụ huynh theo tiêu chí nào?', '[{"key":"A","text":"Họ tên","correct":false},{"key":"B","text":"Số điện thoại","correct":false},{"key":"C","text":"Email","correct":true},{"key":"D","text":"Tên kết hợp địa chỉ","correct":false}]'::jsonb, 'Vì vậy email là cột quan trọng nhất trong file. Bỏ trống thì mỗi dòng thành một phụ huynh riêng.', '{"option.A":{"vi":"Họ tên"},"option.B":{"vi":"Số điện thoại"},"option.C":{"vi":"Email"},"option.D":{"vi":"Tên kết hợp địa chỉ"}}'::jsonb),
    ('shared-resources-people-across-chain', 5, 'Hệ thống gom trùng học viên theo tiêu chí nào?', '[{"key":"A","text":"Chỉ họ tên","correct":false},{"key":"B","text":"Họ tên và ngày sinh","correct":false},{"key":"C","text":"Họ tên, ngày sinh và phụ huynh","correct":true},{"key":"D","text":"Mã học viên do trung tâm tự đặt","correct":false}]'::jsonb, 'Phải trùng cả ba mới coi là một người, tránh gộp nhầm hai em trùng tên.', '{"option.A":{"vi":"Chỉ họ tên"},"option.B":{"vi":"Họ tên và ngày sinh"},"option.C":{"vi":"Họ tên, ngày sinh và phụ huynh"},"option.D":{"vi":"Mã học viên do trung tâm tự đặt"}}'::jsonb),
    ('shared-resources-people-across-chain', 6, 'Nhân viên chỉ làm mỗi việc quét thẻ ở cổng nên được cấp vai trò nào?', '[{"key":"A","text":"Lễ tân","correct":false},{"key":"B","text":"Học vụ","correct":false},{"key":"C","text":"Nhân viên quét cổng","correct":true},{"key":"D","text":"Tài khoản chủ trung tâm","correct":false}]'::jsonb, 'Cấp vai trò hẹp nhất đủ làm việc. Quyền rộng làm mất manh mối khi cần truy vết.', '{"option.A":{"vi":"Lễ tân"},"option.B":{"vi":"Học vụ"},"option.C":{"vi":"Nhân viên quét cổng"},"option.D":{"vi":"Tài khoản chủ trung tâm"}}'::jsonb),
    ('shared-resources-people-across-chain', 7, 'Cần đưa một người vào danh sách nhân sự nhưng chưa cho họ đăng nhập, phải làm sao?', '[{"key":"A","text":"Không được, mọi nhân viên đều phải có tài khoản","correct":false},{"key":"B","text":"Tạo hồ sơ nhân viên mà không cấp tài khoản, cấp sau lúc nào cũng được","correct":true},{"key":"C","text":"Tạo tài khoản rồi khoá lại ngay","correct":false},{"key":"D","text":"Ghi tạm vào phần ghi chú của trung tâm","correct":false}]'::jsonb, 'Dùng cho người chỉ cần xuất hiện trong danh sách và phân công.', '{"option.A":{"vi":"Không được, mọi nhân viên đều phải có tài khoản"},"option.B":{"vi":"Tạo hồ sơ nhân viên mà không cấp tài khoản, cấp sau lúc nào cũng được"},"option.C":{"vi":"Tạo tài khoản rồi khoá lại ngay"},"option.D":{"vi":"Ghi tạm vào phần ghi chú của trung tâm"}}'::jsonb),
    ('shared-resources-people-across-chain', 8, 'Khoá đào tạo bạn tự soạn ở Academy nội bộ thì ai xem được?', '[{"key":"A","text":"Mọi trung tâm trên MoovPark","correct":false},{"key":"B","text":"Chỉ nhân sự trong chính trung tâm của bạn","correct":true},{"key":"C","text":"Ai có đường dẫn đều xem được","correct":false},{"key":"D","text":"Cả phụ huynh của trung tâm","correct":false}]'::jsonb, 'Khoá nội bộ không lên catalog chung và trung tâm khác không đọc được.', '{"option.A":{"vi":"Mọi trung tâm trên MoovPark"},"option.B":{"vi":"Chỉ nhân sự trong chính trung tâm của bạn"},"option.C":{"vi":"Ai có đường dẫn đều xem được"},"option.D":{"vi":"Cả phụ huynh của trung tâm"}}'::jsonb),
    ('shared-resources-people-across-chain', 9, 'Khi chi nhánh được uỷ quyền Tuyển dụng, trung tâm gốc nhìn thấy gì?', '[{"key":"A","text":"Chỉ tin do root tự đăng","correct":false},{"key":"B","text":"Tin và ứng viên của root cùng toàn bộ chi nhánh trực thuộc","correct":true},{"key":"C","text":"Không thấy dữ liệu của chi nhánh","correct":false},{"key":"D","text":"Chỉ thấy số lượng","correct":false}]'::jsonb, 'Tin neo vào nơi đăng thực tế, còn truy vấn root bao phủ root và các branch con.', '{"option.A":{"vi":"Chỉ tin do root tự đăng"},"option.B":{"vi":"Tin và ứng viên của root cùng toàn bộ chi nhánh trực thuộc"},"option.C":{"vi":"Không thấy dữ liệu của chi nhánh"},"option.D":{"vi":"Chỉ thấy số lượng"}}'::jsonb),
    ('shared-resources-people-across-chain', 10, 'Chi nhánh có thể tuyển ứng viên thành vai trò Kế toán qua luồng tuyển dụng không?', '[{"key":"A","text":"Có, nếu đã có quyền Tuyển dụng","correct":false},{"key":"B","text":"Có, nếu ứng viên đã có tài khoản","correct":false},{"key":"C","text":"Không; quyền Kế toán chỉ chủ trung tâm gốc quyết định","correct":true},{"key":"D","text":"Chỉ được trong gói Hyper License","correct":false}]'::jsonb, 'Quyền Tuyển dụng không phải đường vòng để branch tự cấp quyền tài chính.', '{"option.A":{"vi":"Có, nếu đã có quyền Tuyển dụng"},"option.B":{"vi":"Có, nếu ứng viên đã có tài khoản"},"option.C":{"vi":"Không; quyền Kế toán chỉ chủ trung tâm gốc quyết định"},"option.D":{"vi":"Chỉ được trong gói Hyper License"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 1, 'Bản ghi điểm danh gắn với đơn vị nào?', '[{"key":"A","text":"Ngày","correct":false},{"key":"B","text":"Buổi học của lớp","correct":true},{"key":"C","text":"Tuần học","correct":false},{"key":"D","text":"Học viên","correct":false}]'::jsonb, 'Cùng một ngày mà lớp có hai ca thì đó là hai buổi tách biệt.', '{"option.A":{"vi":"Ngày"},"option.B":{"vi":"Buổi học của lớp"},"option.C":{"vi":"Tuần học"},"option.D":{"vi":"Học viên"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 2, 'Số lượt MoovPass của một học viên bằng gì?', '[{"key":"A","text":"Số do lễ tân nhập tay khi phát thẻ","correct":false},{"key":"B","text":"Số buổi của lớp mà học viên đăng ký","correct":true},{"key":"C","text":"Số ngày còn lại của khoá học","correct":false},{"key":"D","text":"Một con số cố định theo gói cước","correct":false}]'::jsonb, 'Không nhập tay được. Muốn thêm lượt phải đi từ đăng ký, không phải sửa thẻ.', '{"option.A":{"vi":"Số do lễ tân nhập tay khi phát thẻ"},"option.B":{"vi":"Số buổi của lớp mà học viên đăng ký"},"option.C":{"vi":"Số ngày còn lại của khoá học"},"option.D":{"vi":"Một con số cố định theo gói cước"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 3, 'Lượt MoovPass được cấp vào thời điểm nào?', '[{"key":"A","text":"Ngay khi tạo hồ sơ học viên","correct":false},{"key":"B","text":"Khi chi nhánh xác nhận đăng ký","correct":true},{"key":"C","text":"Buổi học đầu tiên của lớp","correct":false},{"key":"D","text":"Khi học viên quét thẻ lần đầu","correct":false}]'::jsonb, 'Đây là lý do học viên đã đóng tiền mà chưa xác nhận thì quét không nhận.', '{"option.A":{"vi":"Ngay khi tạo hồ sơ học viên"},"option.B":{"vi":"Khi chi nhánh xác nhận đăng ký"},"option.C":{"vi":"Buổi học đầu tiên của lớp"},"option.D":{"vi":"Khi học viên quét thẻ lần đầu"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 4, 'Hạn dùng của thẻ MoovPass bắt đầu tính từ khi nào?', '[{"key":"A","text":"Ngày cấp thẻ","correct":false},{"key":"B","text":"Ngày khai giảng lớp","correct":false},{"key":"C","text":"Lần quét đầu tiên","correct":true},{"key":"D","text":"Đầu tháng kế tiếp","correct":false}]'::jsonb, 'Nhờ vậy học viên đóng tiền sớm rồi nghỉ hè hai tháng vẫn không mất hạn.', '{"option.A":{"vi":"Ngày cấp thẻ"},"option.B":{"vi":"Ngày khai giảng lớp"},"option.C":{"vi":"Lần quét đầu tiên"},"option.D":{"vi":"Đầu tháng kế tiếp"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 5, 'Học viên báo đã đóng tiền nhưng quét cổng không nhận. Kiểm tra gì trước tiên?', '[{"key":"A","text":"Thẻ có bị hỏng không","correct":false},{"key":"B","text":"Đăng ký đã được xác nhận chưa","correct":true},{"key":"C","text":"Máy quét có kết nối mạng không","correct":false},{"key":"D","text":"Học viên có đúng lịch học hôm nay không","correct":false}]'::jsonb, 'Chưa xác nhận thì chưa có lượt nào được cấp, quét bao nhiêu lần cũng không nhận. Đây là nguyên nhân của phần lớn ca báo lỗi.', '{"option.A":{"vi":"Thẻ có bị hỏng không"},"option.B":{"vi":"Đăng ký đã được xác nhận chưa"},"option.C":{"vi":"Máy quét có kết nối mạng không"},"option.D":{"vi":"Học viên có đúng lịch học hôm nay không"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 6, 'Lớp khai thiếu số buổi, sửa lại sau khi đã có người đăng ký được xác nhận. Điều gì xảy ra?', '[{"key":"A","text":"Hệ thống cấp bù lượt cho mọi người đã đăng ký","correct":false},{"key":"B","text":"Không cấp bù — phải xử lý ở phía đăng ký của từng học viên","correct":true},{"key":"C","text":"Lượt cũ bị xoá và cấp lại theo số mới","correct":false},{"key":"D","text":"Hệ thống chặn không cho sửa số buổi","correct":false}]'::jsonb, 'Lượt được chốt tại thời điểm xác nhận, sửa lớp về sau không hồi tố.', '{"option.A":{"vi":"Hệ thống cấp bù lượt cho mọi người đã đăng ký"},"option.B":{"vi":"Không cấp bù — phải xử lý ở phía đăng ký của từng học viên"},"option.C":{"vi":"Lượt cũ bị xoá và cấp lại theo số mới"},"option.D":{"vi":"Hệ thống chặn không cho sửa số buổi"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 7, 'Số lượt quét của một ngày trông lệch so với sĩ số thực tế. Nguyên nhân thường gặp nhất?', '[{"key":"A","text":"Máy quét đếm trùng","correct":false},{"key":"B","text":"Ca học muộn bị tính sang ngày kế tiếp theo múi giờ","correct":true},{"key":"C","text":"Học viên quét hộ nhau","correct":false},{"key":"D","text":"Báo cáo cập nhật chậm một ngày","correct":false}]'::jsonb, 'Ngày tính theo múi giờ quốc gia khai trong Cài đặt. Kiểm tra chỗ đó trước khi báo lỗi.', '{"option.A":{"vi":"Máy quét đếm trùng"},"option.B":{"vi":"Ca học muộn bị tính sang ngày kế tiếp theo múi giờ"},"option.C":{"vi":"Học viên quét hộ nhau"},"option.D":{"vi":"Báo cáo cập nhật chậm một ngày"}}'::jsonb),
    ('attendance-and-moovpass-chainwide', 8, 'Phụ huynh khiếu nại về đúng một buổi cụ thể. Mở tab nào của báo cáo điểm danh?', '[{"key":"A","text":"Tổng quan","correct":false},{"key":"B","text":"Theo lớp","correct":false},{"key":"C","text":"Theo học viên","correct":false},{"key":"D","text":"Theo buổi","correct":true}]'::jsonb, 'Mỗi tab trả lời một câu hỏi khác nhau; tab Theo buổi dùng để soát từng buổi.', '{"option.A":{"vi":"Tổng quan"},"option.B":{"vi":"Theo lớp"},"option.C":{"vi":"Theo học viên"},"option.D":{"vi":"Theo buổi"}}'::jsonb),
    ('finance-and-subscription', 1, 'Doanh thu được ghi nhận vào thời điểm nào?', '[{"key":"A","text":"Khi phụ huynh chuyển khoản","correct":false},{"key":"B","text":"Khi chi nhánh xác nhận đăng ký","correct":true},{"key":"C","text":"Khi học viên học xong khoá","correct":false},{"key":"D","text":"Cuối mỗi tháng","correct":false}]'::jsonb, 'Doanh thu tháng thấp bất thường thì việc đầu tiên là tìm đăng ký đã thu tiền mà quên xác nhận.', '{"option.A":{"vi":"Khi phụ huynh chuyển khoản"},"option.B":{"vi":"Khi chi nhánh xác nhận đăng ký"},"option.C":{"vi":"Khi học viên học xong khoá"},"option.D":{"vi":"Cuối mỗi tháng"}}'::jsonb),
    ('finance-and-subscription', 2, 'Để xác nhận được một đăng ký, cần có đủ những gì? (chọn tất cả đáp án đúng)', '[{"key":"A","text":"Tài khoản ngân hàng đã khai","correct":true},{"key":"B","text":"Chứng từ thanh toán đính kèm","correct":true},{"key":"C","text":"Chữ ký điện tử của phụ huynh","correct":false},{"key":"D","text":"Phê duyệt của trung tâm gốc","correct":false}]'::jsonb, 'Xác nhận vừa ghi nhận doanh thu vừa cấp lượt vào cổng — một thao tác hai hệ quả thật thì phải có bằng chứng đi kèm.', '{"option.A":{"vi":"Tài khoản ngân hàng đã khai"},"option.B":{"vi":"Chứng từ thanh toán đính kèm"},"option.C":{"vi":"Chữ ký điện tử của phụ huynh"},"option.D":{"vi":"Phê duyệt của trung tâm gốc"}}'::jsonb),
    ('finance-and-subscription', 3, 'Gói Trial hiện có hạn mức tài khoản ngân hàng là bao nhiêu?', '[{"key":"A","text":"0","correct":false},{"key":"B","text":"1","correct":true},{"key":"C","text":"3","correct":false},{"key":"D","text":"Không giới hạn","correct":false}]'::jsonb, 'Cấu hình hiện tại cho Trial một tài khoản để thử luồng thu tiền; backend vẫn chặn khi vượt hạn mức.', '{"option.A":{"vi":"0"},"option.B":{"vi":"1"},"option.C":{"vi":"3"},"option.D":{"vi":"Không giới hạn"}}'::jsonb),
    ('finance-and-subscription', 4, '"Hoá đơn gói cước" là loại nào?', '[{"key":"A","text":"Phụ huynh trả tiền cho trung tâm","correct":false},{"key":"B","text":"Trung tâm trả tiền cho MoovPark","correct":true},{"key":"C","text":"Chi nhánh trả tiền cho trung tâm gốc","correct":false},{"key":"D","text":"Hoá đơn VAT do cơ quan thuế phát hành","correct":false}]'::jsonb, 'Hai loại hoá đơn chảy ngược chiều nhau, cộng gộp là ra báo cáo sai.', '{"option.A":{"vi":"Phụ huynh trả tiền cho trung tâm"},"option.B":{"vi":"Trung tâm trả tiền cho MoovPark"},"option.C":{"vi":"Chi nhánh trả tiền cho trung tâm gốc"},"option.D":{"vi":"Hoá đơn VAT do cơ quan thuế phát hành"}}'::jsonb),
    ('finance-and-subscription', 5, 'Cần hoá đơn VAT cho khoản mua gói cước thì làm thế nào?', '[{"key":"A","text":"Gọi điện cho MoovPark","correct":false},{"key":"B","text":"Gửi email tới bộ phận kế toán","correct":false},{"key":"C","text":"Gửi yêu cầu ngay trong trang quản trị, phần lịch sử mua gói","correct":true},{"key":"D","text":"Tự xuất từ màn Hoá đơn","correct":false}]'::jsonb, 'Yêu cầu gửi trong hệ thống có dấu vết và kế toán MoovPark xử lý theo đó.', '{"option.A":{"vi":"Gọi điện cho MoovPark"},"option.B":{"vi":"Gửi email tới bộ phận kế toán"},"option.C":{"vi":"Gửi yêu cầu ngay trong trang quản trị, phần lịch sử mua gói"},"option.D":{"vi":"Tự xuất từ màn Hoá đơn"}}'::jsonb),
    ('finance-and-subscription', 6, 'Chạm trần hạn mức của gói thì điều gì xảy ra?', '[{"key":"A","text":"Hệ thống cảnh báo nhưng vẫn cho tạo thêm","correct":false},{"key":"B","text":"Hệ thống không cho tạo thêm","correct":true},{"key":"C","text":"Tự động nâng gói và tính thêm phí","correct":false},{"key":"D","text":"Dữ liệu cũ nhất bị lưu trữ để nhường chỗ","correct":false}]'::jsonb, 'Chặn thật. Nên theo dõi trước, đừng để phát hiện lúc đang nhập danh sách đầu kỳ.', '{"option.A":{"vi":"Hệ thống cảnh báo nhưng vẫn cho tạo thêm"},"option.B":{"vi":"Hệ thống không cho tạo thêm"},"option.C":{"vi":"Tự động nâng gói và tính thêm phí"},"option.D":{"vi":"Dữ liệu cũ nhất bị lưu trữ để nhường chỗ"}}'::jsonb),
    ('finance-and-subscription', 7, 'Cách nào không giúp nới hạn mức?', '[{"key":"A","text":"Mua thêm suất học viên","correct":false},{"key":"B","text":"Mua thêm suất chi nhánh","correct":false},{"key":"C","text":"Nâng gói cước","correct":false},{"key":"D","text":"Tạo thêm một tài khoản trung tâm khác","correct":true}]'::jsonb, 'Tách trung tâm chỉ làm dữ liệu vụn ra và không báo cáo tổng hợp được.', '{"option.A":{"vi":"Mua thêm suất học viên"},"option.B":{"vi":"Mua thêm suất chi nhánh"},"option.C":{"vi":"Nâng gói cước"},"option.D":{"vi":"Tạo thêm một tài khoản trung tâm khác"}}'::jsonb),
    ('finance-and-subscription', 8, 'Doanh thu trên báo cáo lệch với số tiền thực nhận trong tài khoản ngân hàng. Nhận định đúng?', '[{"key":"A","text":"Chắc chắn có gian lận, phải khoá tài khoản chi nhánh ngay","correct":false},{"key":"B","text":"Bình thường, vì hai bên tính theo hai mốc khác nhau; chênh lệch kéo dài mới đáng soát","correct":true},{"key":"C","text":"Lỗi hệ thống, cần báo MoovPark","correct":false},{"key":"D","text":"Do chưa xuất hoá đơn VAT","correct":false}]'::jsonb, 'Báo cáo tính theo thời điểm xác nhận, ngân hàng tính theo tiền về.', '{"option.A":{"vi":"Chắc chắn có gian lận, phải khoá tài khoản chi nhánh ngay"},"option.B":{"vi":"Bình thường, vì hai bên tính theo hai mốc khác nhau; chênh lệch kéo dài mới đáng soát"},"option.C":{"vi":"Lỗi hệ thống, cần báo MoovPark"},"option.D":{"vi":"Do chưa xuất hoá đơn VAT"}}'::jsonb),
    ('finance-and-subscription', 9, 'Chi nhánh gửi đề xuất thưởng tháng 8 nhưng root chưa tạo kỳ lương tháng 8. Khi root bấm duyệt thì sao?', '[{"key":"A","text":"Hệ thống tự tạo kỳ lương","correct":false},{"key":"B","text":"Đề xuất tự chuyển sang tháng gần nhất","correct":false},{"key":"C","text":"Hệ thống yêu cầu tạo kỳ lương trước","correct":true},{"key":"D","text":"Đề xuất bị xoá","correct":false}]'::jsonb, 'Chỉ kỳ đúng tháng ở trạng thái Nháp mới nhận được dòng đề xuất.', '{"option.A":{"vi":"Hệ thống tự tạo kỳ lương"},"option.B":{"vi":"Đề xuất tự chuyển sang tháng gần nhất"},"option.C":{"vi":"Hệ thống yêu cầu tạo kỳ lương trước"},"option.D":{"vi":"Đề xuất bị xoá"}}'::jsonb),
    ('finance-and-subscription', 10, 'Ai được duyệt chi và đánh dấu kỳ lương đã chi?', '[{"key":"A","text":"Chủ chi nhánh","correct":false},{"key":"B","text":"Nhân sự chi nhánh","correct":false},{"key":"C","text":"Kế toán root","correct":false},{"key":"D","text":"Chủ trung tâm gốc","correct":true}]'::jsonb, 'Kế toán root có thể chuẩn bị dữ liệu thường ngày, nhưng quyết định duyệt/chi vẫn thuộc chủ trung tâm.', '{"option.A":{"vi":"Chủ chi nhánh"},"option.B":{"vi":"Nhân sự chi nhánh"},"option.C":{"vi":"Kế toán root"},"option.D":{"vi":"Chủ trung tâm gốc"}}'::jsonb),
    ('finance-and-subscription', 11, 'Hạn mức tài khoản ngân hàng được tính trên phạm vi nào?', '[{"key":"A","text":"Từng branch có một hạn mức riêng","correct":false},{"key":"B","text":"Root và các branch trực thuộc dùng chung hạn mức của tenant","correct":true},{"key":"C","text":"Chỉ đếm tài khoản inactive","correct":false},{"key":"D","text":"Chỉ đếm tài khoản branch","correct":false}]'::jsonb, 'Uỷ quyền cho nhiều branch không tạo đường vòng để vượt quota gói.', '{"option.A":{"vi":"Từng branch có một hạn mức riêng"},"option.B":{"vi":"Root và các branch trực thuộc dùng chung hạn mức của tenant"},"option.C":{"vi":"Chỉ đếm tài khoản inactive"},"option.D":{"vi":"Chỉ đếm tài khoản branch"}}'::jsonb),
    ('admissions-and-communications', 1, 'Inbox gom những nguồn nào? (chọn tất cả đáp án đúng)', '[{"key":"A","text":"Yêu cầu tư vấn từ form đăng ký quan tâm","correct":true},{"key":"B","text":"Đơn hàng của khách vãng lai","correct":true},{"key":"C","text":"Đăng ký sự kiện","correct":true},{"key":"D","text":"Tin nhắn giữa giáo viên và phụ huynh","correct":false}]'::jsonb, 'Ba nguồn đầu cùng một người xử lý và cùng một nhịp. Tin nhắn lớp là kênh khác.', '{"option.A":{"vi":"Yêu cầu tư vấn từ form đăng ký quan tâm"},"option.B":{"vi":"Đơn hàng của khách vãng lai"},"option.C":{"vi":"Đăng ký sự kiện"},"option.D":{"vi":"Tin nhắn giữa giáo viên và phụ huynh"}}'::jsonb),
    ('admissions-and-communications', 2, 'Lỗi phổ biến nhất khi dùng Inbox là gì?', '[{"key":"A","text":"Xoá nhầm yêu cầu của khách","correct":false},{"key":"B","text":"Không cập nhật trạng thái sau khi đã gọi","correct":true},{"key":"C","text":"Trả lời quá nhanh làm khách khó chịu","correct":false},{"key":"D","text":"Gán sai nhân viên phụ trách","correct":false}]'::jsonb, 'Không ghi thì hôm sau người khác gọi lại lần nữa, còn khách thật sự cần gọi thì rơi mất. Đây là lỗi vận hành, không phải lỗi phần mềm.', '{"option.A":{"vi":"Xoá nhầm yêu cầu của khách"},"option.B":{"vi":"Không cập nhật trạng thái sau khi đã gọi"},"option.C":{"vi":"Trả lời quá nhanh làm khách khó chịu"},"option.D":{"vi":"Gán sai nhân viên phụ trách"}}'::jsonb),
    ('admissions-and-communications', 3, 'Trợ lý Moov AI trả lời khách dựa trên nguồn nào?', '[{"key":"A","text":"Dữ liệu chung của mọi trung tâm trên MoovPark","correct":false},{"key":"B","text":"Thông tin trung tâm bạn đã khai: chương trình, học phí, cơ sở, câu hỏi thường gặp","correct":true},{"key":"C","text":"Nội dung trang mạng xã hội của trung tâm","correct":false},{"key":"D","text":"Lịch sử chat của các trung tâm khác","correct":false}]'::jsonb, 'Khai càng đủ thì càng ít câu bị trả lời sai. Đây cũng là cách sửa khi AI trả lời sai.', '{"option.A":{"vi":"Dữ liệu chung của mọi trung tâm trên MoovPark"},"option.B":{"vi":"Thông tin trung tâm bạn đã khai: chương trình, học phí, cơ sở, câu hỏi thường gặp"},"option.C":{"vi":"Nội dung trang mạng xã hội của trung tâm"},"option.D":{"vi":"Lịch sử chat của các trung tâm khác"}}'::jsonb),
    ('admissions-and-communications', 4, 'Trung tâm đặt được tối đa bao nhiêu câu hỏi gợi ý cho Moov AI?', '[{"key":"A","text":"3","correct":false},{"key":"B","text":"5","correct":true},{"key":"C","text":"10","correct":false},{"key":"D","text":"Không giới hạn","correct":false}]'::jsonb, 'Chọn đúng những câu khách hay hỏi nhất thì tỉ lệ khách mở lời tăng rõ.', '{"option.A":{"vi":"3"},"option.B":{"vi":"5"},"option.C":{"vi":"10"},"option.D":{"vi":"Không giới hạn"}}'::jsonb),
    ('admissions-and-communications', 5, 'Việc nên làm định kỳ với Moov AI là gì?', '[{"key":"A","text":"Xoá lịch sử chat cho nhẹ hệ thống","correct":false},{"key":"B","text":"Đọc lịch sử chat, thấy câu trả lời sai thì bổ sung thông tin trung tâm","correct":true},{"key":"C","text":"Đổi câu hỏi gợi ý mỗi tuần","correct":false},{"key":"D","text":"Tắt trợ lý ngoài giờ hành chính","correct":false}]'::jsonb, 'Bổ sung thông tin là cách duy nhất để trợ lý khá lên.', '{"option.A":{"vi":"Xoá lịch sử chat cho nhẹ hệ thống"},"option.B":{"vi":"Đọc lịch sử chat, thấy câu trả lời sai thì bổ sung thông tin trung tâm"},"option.C":{"vi":"Đổi câu hỏi gợi ý mỗi tuần"},"option.D":{"vi":"Tắt trợ lý ngoài giờ hành chính"}}'::jsonb),
    ('admissions-and-communications', 6, 'Thông báo nhắm được theo tiêu chí nào?', '[{"key":"A","text":"Chỉ theo toàn bộ trung tâm","correct":false},{"key":"B","text":"Theo lớp và theo chi nhánh","correct":true},{"key":"C","text":"Theo từng phụ huynh riêng lẻ","correct":false},{"key":"D","text":"Theo độ tuổi học viên","correct":false}]'::jsonb, 'Gửi tin chỉ liên quan hai lớp cho cả chuỗi là cách nhanh nhất để lần sau không ai đọc nữa.', '{"option.A":{"vi":"Chỉ theo toàn bộ trung tâm"},"option.B":{"vi":"Theo lớp và theo chi nhánh"},"option.C":{"vi":"Theo từng phụ huynh riêng lẻ"},"option.D":{"vi":"Theo độ tuổi học viên"}}'::jsonb),
    ('admissions-and-communications', 7, 'Sau khi bấm gửi thông báo, có thu hồi được không?', '[{"key":"A","text":"Được, trong vòng 5 phút","correct":false},{"key":"B","text":"Được, nếu người nhận chưa mở","correct":false},{"key":"C","text":"Không thu hồi được","correct":true},{"key":"D","text":"Được, nhưng phải nhờ MoovPark","correct":false}]'::jsonb, 'Vì vậy phải đọc lại tiêu đề và kiểm tra danh sách lớp trước khi gửi.', '{"option.A":{"vi":"Được, trong vòng 5 phút"},"option.B":{"vi":"Được, nếu người nhận chưa mở"},"option.C":{"vi":"Không thu hồi được"},"option.D":{"vi":"Được, nhưng phải nhờ MoovPark"}}'::jsonb),
    ('admissions-and-communications', 8, 'Banner của trung tâm hiển thị ở đâu?', '[{"key":"A","text":"Trên trang chủ moovpark.com","correct":false},{"key":"B","text":"Trong ứng dụng của phụ huynh","correct":true},{"key":"C","text":"Trên kênh tuyển dụng","correct":false},{"key":"D","text":"Trong trang quản trị của nhân viên","correct":false}]'::jsonb, 'Đây là kênh vào thẳng màn hình khách hàng hiện tại, nên đừng dùng cho tin vụn.', '{"option.A":{"vi":"Trên trang chủ moovpark.com"},"option.B":{"vi":"Trong ứng dụng của phụ huynh"},"option.C":{"vi":"Trên kênh tuyển dụng"},"option.D":{"vi":"Trong trang quản trị của nhân viên"}}'::jsonb),
    ('reports-certificates-and-reviews', 1, 'Ai dựng mẫu báo cáo và ai điền nội dung?', '[{"key":"A","text":"Giáo viên dựng mẫu, trung tâm duyệt","correct":false},{"key":"B","text":"Trung tâm dựng mẫu, giáo viên điền cho từng học viên","correct":true},{"key":"C","text":"Mỗi chi nhánh tự dựng mẫu riêng","correct":false},{"key":"D","text":"MoovPark cung cấp mẫu cố định, không sửa được","correct":false}]'::jsonb, 'Tách như vậy để mọi báo cáo phát ra trông như của cùng một thương hiệu.', '{"option.A":{"vi":"Giáo viên dựng mẫu, trung tâm duyệt"},"option.B":{"vi":"Trung tâm dựng mẫu, giáo viên điền cho từng học viên"},"option.C":{"vi":"Mỗi chi nhánh tự dựng mẫu riêng"},"option.D":{"vi":"MoovPark cung cấp mẫu cố định, không sửa được"}}'::jsonb),
    ('reports-certificates-and-reviews', 2, 'Số tiêu chí nên có trong một mẫu báo cáo?', '[{"key":"A","text":"Càng nhiều càng chi tiết, không giới hạn","correct":false},{"key":"B","text":"Khoảng 8–10","correct":true},{"key":"C","text":"Đúng 3","correct":false},{"key":"D","text":"Chỉ cần một phần nhận xét tự do","correct":false}]'::jsonb, 'Dài hơn thì giáo viên chấm cho xong, và phụ huynh cũng không đọc hết.', '{"option.A":{"vi":"Càng nhiều càng chi tiết, không giới hạn"},"option.B":{"vi":"Khoảng 8–10"},"option.C":{"vi":"Đúng 3"},"option.D":{"vi":"Chỉ cần một phần nhận xét tự do"}}'::jsonb),
    ('reports-certificates-and-reviews', 3, 'Tiêu chí nào dùng được tốt hơn trong mẫu báo cáo?', '[{"key":"A","text":"\"Chăm chỉ\"","correct":false},{"key":"B","text":"\"Có tố chất\"","correct":false},{"key":"C","text":"\"Hoàn thành bài tập về nhà\"","correct":true},{"key":"D","text":"\"Ngoan\"","correct":false}]'::jsonb, 'Tiêu chí phải quan sát được trong lớp thì ai chấm cũng ra kết quả như nhau.', '{"option.A":{"vi":"\"Chăm chỉ\""},"option.B":{"vi":"\"Có tố chất\""},"option.C":{"vi":"\"Hoàn thành bài tập về nhà\""},"option.D":{"vi":"\"Ngoan\""}}'::jsonb),
    ('reports-certificates-and-reviews', 4, 'Cấu hình an toàn mặc định cho mẫu chứng chỉ là gì?', '[{"key":"A","text":"Root quản lý mẫu chung; chỉ branch được cấp quyền riêng mới tự quản mẫu","correct":true},{"key":"B","text":"Mọi chi nhánh luôn tự dựng mẫu","correct":false},{"key":"C","text":"Từng lớp tự tạo mẫu khi kết thúc khoá","correct":false},{"key":"D","text":"MoovPark cấp sẵn và không ai sửa được","correct":false}]'::jsonb, 'Quyền cấp chứng chỉ không tự động bao gồm quyền sửa mẫu credential.', '{"option.A":{"vi":"Root quản lý mẫu chung; chỉ branch được cấp quyền riêng mới tự quản mẫu"},"option.B":{"vi":"Mọi chi nhánh luôn tự dựng mẫu"},"option.C":{"vi":"Từng lớp tự tạo mẫu khi kết thúc khoá"},"option.D":{"vi":"MoovPark cấp sẵn và không ai sửa được"}}'::jsonb),
    ('reports-certificates-and-reviews', 5, 'Trước khi cấp chứng chỉ hàng loạt cho cả lớp, nên làm gì?', '[{"key":"A","text":"Gửi mẫu cho phụ huynh duyệt trước","correct":false},{"key":"B","text":"Xuất thử một bản cho học viên có tên dài và có dấu","correct":true},{"key":"C","text":"In thử ra giấy A4","correct":false},{"key":"D","text":"Không cần, hệ thống tự căn chỉnh","correct":false}]'::jsonb, 'Để phát hiện sớm tên tràn khung hoặc dấu tiếng Việt bị cắt.', '{"option.A":{"vi":"Gửi mẫu cho phụ huynh duyệt trước"},"option.B":{"vi":"Xuất thử một bản cho học viên có tên dài và có dấu"},"option.C":{"vi":"In thử ra giấy A4"},"option.D":{"vi":"Không cần, hệ thống tự căn chỉnh"}}'::jsonb),
    ('reports-certificates-and-reviews', 6, 'Phụ huynh nhận chứng chỉ bằng cách nào?', '[{"key":"A","text":"Trung tâm gửi file qua tin nhắn","correct":false},{"key":"B","text":"Tải PDF trực tiếp trong ứng dụng","correct":true},{"key":"C","text":"Nhận bản in tại quầy lễ tân","correct":false},{"key":"D","text":"Qua email do hệ thống gửi","correct":false}]'::jsonb, 'Không cần trung tâm gửi tay từng người.', '{"option.A":{"vi":"Trung tâm gửi file qua tin nhắn"},"option.B":{"vi":"Tải PDF trực tiếp trong ứng dụng"},"option.C":{"vi":"Nhận bản in tại quầy lễ tân"},"option.D":{"vi":"Qua email do hệ thống gửi"}}'::jsonb),
    ('reports-certificates-and-reviews', 7, 'Nhận được một đánh giá thấp, nên xử lý trong khoảng thời gian nào?', '[{"key":"A","text":"Trong 48 giờ","correct":true},{"key":"B","text":"Trong vòng một tuần","correct":false},{"key":"C","text":"Cuối tháng, gom lại xử lý một lượt","correct":false},{"key":"D","text":"Chỉ xử lý nếu phụ huynh chủ động liên hệ lại","correct":false}]'::jsonb, 'Gọi muộn thì phụ huynh đã kể cho người khác nghe rồi.', '{"option.A":{"vi":"Trong 48 giờ"},"option.B":{"vi":"Trong vòng một tuần"},"option.C":{"vi":"Cuối tháng, gom lại xử lý một lượt"},"option.D":{"vi":"Chỉ xử lý nếu phụ huynh chủ động liên hệ lại"}}'::jsonb),
    ('reports-certificates-and-reviews', 8, 'Cùng một ý kiến xuất hiện lặp lại ở nhiều chi nhánh khác nhau. Điều đó có nghĩa gì?', '[{"key":"A","text":"Một giáo viên đang làm chưa tốt","correct":false},{"key":"B","text":"Vấn đề quy trình của cả chuỗi, nên sửa bằng tài liệu đào tạo nội bộ","correct":true},{"key":"C","text":"Trùng hợp ngẫu nhiên, chưa cần xử lý","correct":false},{"key":"D","text":"Đối thủ đang đánh giá xấu","correct":false}]'::jsonb, 'Lặp ở nhiều nơi thì nguyên nhân nằm ở quy trình chung, nhắc nhở từng người không giải quyết được.', '{"option.A":{"vi":"Một giáo viên đang làm chưa tốt"},"option.B":{"vi":"Vấn đề quy trình của cả chuỗi, nên sửa bằng tài liệu đào tạo nội bộ"},"option.C":{"vi":"Trùng hợp ngẫu nhiên, chưa cần xử lý"},"option.D":{"vi":"Đối thủ đang đánh giá xấu"}}'::jsonb),
    ('reports-certificates-and-reviews', 9, 'Branch chỉ có quyền Cấp chứng chỉ nhưng không có quyền Quản lý mẫu sẽ làm được gì?', '[{"key":"A","text":"Không vào được trang Chứng chỉ","correct":false},{"key":"B","text":"Cấp/thu hồi trong phạm vi mình, đọc mẫu dùng được nhưng không tạo/sửa/xoá mẫu","correct":true},{"key":"C","text":"Sửa được mẫu của root","correct":false},{"key":"D","text":"Xoá được chứng chỉ của branch khác","correct":false}]'::jsonb, 'UI giới hạn thao tác và backend kiểm tra cả capability lẫn tenant/branch scope.', '{"option.A":{"vi":"Không vào được trang Chứng chỉ"},"option.B":{"vi":"Cấp/thu hồi trong phạm vi mình, đọc mẫu dùng được nhưng không tạo/sửa/xoá mẫu"},"option.C":{"vi":"Sửa được mẫu của root"},"option.D":{"vi":"Xoá được chứng chỉ của branch khác"}}'::jsonb);

UPDATE academy_quiz_questions AS question SET
    question = seed.question,
    question_i18n = (pg_temp.academy_safe_jsonb(question.question_i18n) || jsonb_build_object('vi', seed.question))::text,
    options_json = seed.options_json::text,
    options_i18n = (
        SELECT jsonb_object_agg(keys.key,
            COALESCE(pg_temp.academy_safe_jsonb(question.options_i18n) -> keys.key, '{}')
            || COALESCE(seed.options_i18n -> keys.key, '{}'))::text
        FROM jsonb_object_keys(pg_temp.academy_safe_jsonb(question.options_i18n) || seed.options_i18n) AS keys(key)
    ),
    explanation = seed.explanation,
    explanation_i18n = CASE WHEN seed.explanation IS NULL THEN question.explanation_i18n
        ELSE (pg_temp.academy_safe_jsonb(question.explanation_i18n) || jsonb_build_object('vi', seed.explanation))::text END,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_seed_questions seed
JOIN academy_courses course ON course.slug = seed.course_slug
JOIN academy_quizzes quiz ON quiz.course_id = course.id
WHERE question.id = (
    SELECT candidate.id FROM academy_quiz_questions candidate
    WHERE candidate.quiz_id = quiz.id AND candidate.sort_order = seed.sort_order
    ORDER BY candidate.id LIMIT 1
);
INSERT INTO academy_quiz_questions (
    quiz_id, question, question_i18n, options_json, options_i18n,
    explanation, explanation_i18n, sort_order, created_at, updated_at
)
SELECT quiz.id, seed.question, jsonb_build_object('vi', seed.question)::text,
       seed.options_json::text, seed.options_i18n::text, seed.explanation,
       CASE WHEN seed.explanation IS NULL THEN NULL ELSE jsonb_build_object('vi', seed.explanation)::text END,
       seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM _academy_seed_questions seed
JOIN academy_courses course ON course.slug = seed.course_slug
JOIN academy_quizzes quiz ON quiz.course_id = course.id
WHERE NOT EXISTS (
    SELECT 1 FROM academy_quiz_questions question
    WHERE question.quiz_id = quiz.id AND question.sort_order = seed.sort_order
);

CREATE TEMP TABLE _academy_seed_verification (
    courses INTEGER NOT NULL CONSTRAINT academy_seed_expected_6_courses CHECK (courses = 6),
    modules INTEGER NOT NULL CONSTRAINT academy_seed_expected_12_modules CHECK (modules >= 12),
    lessons INTEGER NOT NULL CONSTRAINT academy_seed_expected_23_lessons CHECK (lessons >= 23),
    final_quizzes INTEGER NOT NULL CONSTRAINT academy_seed_expected_6_final_quizzes CHECK (final_quizzes = 6),
    questions INTEGER NOT NULL CONSTRAINT academy_seed_expected_58_questions CHECK (questions >= 58),
    invalid_i18n INTEGER NOT NULL CONSTRAINT academy_seed_i18n_must_be_valid CHECK (invalid_i18n = 0)
) ON COMMIT DROP;
INSERT INTO _academy_seed_verification
WITH invalid AS (
        SELECT 'course:' || course.id AS ref
        FROM academy_courses course
        JOIN _academy_seed_courses seed ON seed.slug = course.slug
        WHERE NOT (pg_temp.academy_safe_jsonb(course.title_i18n) ? 'vi')
           OR NOT (pg_temp.academy_safe_jsonb(course.summary_i18n) ? 'vi')
           OR NOT (pg_temp.academy_safe_jsonb(course.description_i18n) ? 'vi')
        UNION ALL
        SELECT 'module:' || module.id
        FROM academy_modules module
        JOIN academy_courses course ON course.id = module.course_id
        JOIN _academy_seed_courses seed ON seed.slug = course.slug
        JOIN _academy_seed_modules seeded_module ON seeded_module.course_slug = course.slug AND seeded_module.sort_order = module.sort_order
        WHERE module.id = (
            SELECT candidate.id FROM academy_modules candidate
            WHERE candidate.course_id = course.id AND candidate.sort_order = seeded_module.sort_order
            ORDER BY candidate.id LIMIT 1
        )
          AND NOT (pg_temp.academy_safe_jsonb(module.title_i18n) ? 'vi')
        UNION ALL
        SELECT 'lesson:' || lesson.id
        FROM academy_lessons lesson
        JOIN academy_modules module ON module.id = lesson.module_id
        JOIN academy_courses course ON course.id = module.course_id
        JOIN _academy_seed_courses seed ON seed.slug = course.slug
        JOIN _academy_seed_lessons seeded_lesson ON seeded_lesson.course_slug = course.slug AND seeded_lesson.module_order = module.sort_order AND seeded_lesson.slug = lesson.slug
        WHERE module.id = (
            SELECT candidate.id FROM academy_modules candidate
            WHERE candidate.course_id = course.id AND candidate.sort_order = seeded_lesson.module_order
            ORDER BY candidate.id LIMIT 1
        )
          AND (NOT (pg_temp.academy_safe_jsonb(lesson.title_i18n) ? 'vi')
           OR NOT (pg_temp.academy_safe_jsonb(lesson.content_html_i18n) ? 'vi')
           OR (lesson.practice_label IS NOT NULL AND NOT (pg_temp.academy_safe_jsonb(lesson.practice_label_i18n) ? 'vi')))
        UNION ALL
        SELECT 'question:' || question.id
        FROM academy_quiz_questions question
        JOIN academy_quizzes quiz ON quiz.id = question.quiz_id
        JOIN academy_courses course ON course.id = quiz.course_id
        JOIN _academy_seed_courses seed ON seed.slug = course.slug
        JOIN _academy_seed_questions seeded_question ON seeded_question.course_slug = course.slug AND seeded_question.sort_order = question.sort_order
        WHERE question.id = (
            SELECT candidate.id FROM academy_quiz_questions candidate
            WHERE candidate.quiz_id = quiz.id AND candidate.sort_order = seeded_question.sort_order
            ORDER BY candidate.id LIMIT 1
        )
          AND (NOT (pg_temp.academy_safe_jsonb(question.question_i18n) ? 'vi')
           OR (question.explanation IS NOT NULL AND NOT (pg_temp.academy_safe_jsonb(question.explanation_i18n) ? 'vi'))
           OR EXISTS (
               SELECT 1 FROM jsonb_array_elements(question.options_json::jsonb) option
               WHERE NOT (pg_temp.academy_safe_jsonb(question.options_i18n) ? ('option.' || option->>'key'))
                  OR NOT ((pg_temp.academy_safe_jsonb(question.options_i18n) -> ('option.' || option->>'key')) ? 'vi')
           ))
)
SELECT
    (SELECT COUNT(*) FROM academy_courses course JOIN _academy_seed_courses seed ON seed.slug = course.slug),
    (SELECT COUNT(*) FROM academy_modules module JOIN academy_courses course ON course.id = module.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug),
    (SELECT COUNT(*) FROM academy_lessons lesson JOIN academy_modules module ON module.id = lesson.module_id JOIN academy_courses course ON course.id = module.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug),
    (SELECT COUNT(*) FROM academy_quizzes quiz JOIN academy_courses course ON course.id = quiz.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug WHERE quiz.lesson_id IS NULL),
    (SELECT COUNT(*) FROM academy_quiz_questions question JOIN academy_quizzes quiz ON quiz.id = question.quiz_id JOIN academy_courses course ON course.id = quiz.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug),
    (SELECT COUNT(*) FROM invalid);
SELECT 'Academy CENTER seed OK' AS status, courses, modules, lessons, final_quizzes, questions, invalid_i18n
FROM _academy_seed_verification;

COMMIT;
