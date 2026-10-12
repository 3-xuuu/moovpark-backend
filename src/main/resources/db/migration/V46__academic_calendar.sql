-- V46 — Lịch học vụ: năm học, loại kỳ, kỳ (cây), kỳ ↔ lớp (docs/HOC_BA_DIEN_TU_PLAN.md H1, §3.1, §3.7c, §4.1).
--
-- Trước đây không có thực thể "kỳ học": phiếu đánh giá (reports) chỉ có cột term là chuỗi tự do, nên không biết kỳ nào đã
-- chấm xong, kỳ nào được khoá, và "kỳ trước" của một phiếu phải đoán. Migration này dựng khung lịch; vòng đời phiếu gắn
-- vào kỳ làm ở bước sau (H1b), khung đánh giá + phiên bản ở H2.
--
-- Mọi bảng neo ở root tenant (trung tâm mẹ): chi nhánh dùng chung lịch của trung tâm. Không có dữ liệu thật nên không backfill.

-- Năm học: khoảng tuỳ ý (tháng 1–12, 9–6, 4–3...). Chứa các kỳ.
CREATE TABLE academic_years (
    id             SERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    name_i18n      TEXT    NOT NULL,
    start_date     DATE    NOT NULL,
    end_date       DATE    NOT NULL,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT ck_academic_years_dates CHECK (end_date >= start_date)
);
CREATE INDEX idx_academic_years_root ON academic_years(root_tenant_id, start_date DESC);

-- Loại kỳ do trung tâm tự định nghĩa (Học kỳ, Trimestre, Quarter, Giữa kỳ...): không phải enum cứng vì mỗi nước một khác.
CREATE TABLE period_types (
    id             SERIAL PRIMARY KEY,
    root_tenant_id INTEGER     NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    code           VARCHAR(40) NOT NULL,
    label_i18n     TEXT        NOT NULL,
    sort_order     INTEGER     NOT NULL DEFAULT 0,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT uq_period_types_root_code UNIQUE (root_tenant_id, code)
);

-- Kỳ: đơn vị chấm và khoá. parent_id tạo cây (năm → học kỳ → giữa kỳ / cuối kỳ).
--
-- year_id nullable: kỳ tự sinh theo lớp (source_class_id) không nằm trong năm học nào — trung tâm nhỏ chỉ khai lớp có
-- ngày khai giảng / bế giảng vẫn có kỳ để làm học bạ mà không phải dựng năm học trước.
-- status: OPEN (đang học) → GRADING (đang chấm) → LOCKED (đã khoá sổ). Khoá là trạng thái của KỲ, không của phiếu.
-- grading_due_at / release_at là giờ địa phương của trung tâm (múi giờ của trung tâm — thêm cùng cài đặt ở H3).
CREATE TABLE academic_periods (
    id                SERIAL PRIMARY KEY,
    root_tenant_id    INTEGER      NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    year_id           INTEGER      REFERENCES academic_years(id) ON DELETE RESTRICT,
    parent_id         INTEGER      REFERENCES academic_periods(id) ON DELETE RESTRICT,
    period_type_id    INTEGER      NOT NULL REFERENCES period_types(id) ON DELETE RESTRICT,
    name_i18n         TEXT         NOT NULL,
    start_date        DATE         NOT NULL,
    end_date          DATE         NOT NULL,
    grading_due_at    TIMESTAMP,
    release_at        TIMESTAMP,
    status            VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    locked_at         TIMESTAMP,
    locked_by_user_id INTEGER,
    unlock_reason     VARCHAR(500),
    source_class_id   INTEGER      REFERENCES classes(id) ON DELETE SET NULL,
    created_at        TIMESTAMP,
    updated_at        TIMESTAMP,
    CONSTRAINT ck_academic_periods_dates  CHECK (end_date >= start_date),
    CONSTRAINT ck_academic_periods_status CHECK (status IN ('OPEN', 'GRADING', 'LOCKED')),
    CONSTRAINT ck_academic_periods_parent CHECK (parent_id IS NULL OR parent_id <> id)
);
CREATE INDEX idx_academic_periods_root_dates ON academic_periods(root_tenant_id, start_date DESC);
CREATE INDEX idx_academic_periods_year       ON academic_periods(year_id) WHERE year_id IS NOT NULL;
CREATE INDEX idx_academic_periods_parent     ON academic_periods(parent_id) WHERE parent_id IS NOT NULL;
-- Mỗi lớp chỉ có tối đa một kỳ tự sinh: chặn tạo trùng khi hai request cùng lưu lớp.
CREATE UNIQUE INDEX uq_academic_periods_source_class ON academic_periods(source_class_id) WHERE source_class_id IS NOT NULL;

-- Lớp thuộc kỳ nào. Một lớp có thể thuộc nhiều kỳ (học kỳ 1 và giữa kỳ của nó), mỗi cặp một dòng.
-- H2 sẽ thêm framework_version_id / layout_version_id / config_snapshot khi kỳ sang GRADING.
CREATE TABLE class_periods (
    id         SERIAL PRIMARY KEY,
    class_id   INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    period_id  INTEGER NOT NULL REFERENCES academic_periods(id) ON DELETE CASCADE,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uq_class_periods UNIQUE (class_id, period_id)
);
CREATE INDEX idx_class_periods_period ON class_periods(period_id);
