/**
 * parse-seed.mjs — đọc 5 file seed SQL của Academy thành mô hình JS.
 *
 * WHY parse SQL thay vì đọc lại docs/ACADEMY_*_COURSES.md?
 * File seed CHÍNH LÀ thứ đang nằm trong DB (đủ 6 ngôn ngữ, đã qua kiểm i18n bằng
 * `?& ARRAY['vi',...]`). Markdown là bản nháp biên soạn, có thể lệch. Mọi thứ sinh
 * ra từ đây (PDF, script gộp khoá) phải khớp DB chứ không khớp bản nháp.
 *
 * Tất cả tuple đều là literal chuỗi SQL với escape '' — tokenizer bên dưới xử lý
 * đúng ngần đó, không cần parser SQL đầy đủ.
 */
import { readFileSync } from "node:fs";
import { join } from "node:path";

export const SEED_DIR = join(import.meta.dirname, "..", "postgresql");

/** role → { file, prefix } — prefix là tiền tố tên temp table trong file đó. */
export const ROLES = {
    CENTER: { file: "seed_academy_center_courses_quizzes.sql", prefix: "_center" },
    COMPLEX: { file: "seed_academy_complex_courses_quizzes.sql", prefix: "_complex" },
    PARTNER: { file: "seed_academy_partner_courses_quizzes.sql", prefix: "_partner" },
    TEACHER: { file: "seed_academy_teacher_courses_quizzes.sql", prefix: "_teacher" },
    RECEPTION: { file: "seed_academy_reception_courses_quizzes.sql", prefix: "_reception" },
    ACADEMIC: { file: "seed_academy_academic_courses_quizzes.sql", prefix: "_academic" },
    SALES: { file: "seed_academy_sales_courses_quizzes.sql", prefix: "_sales" },
    ACCOUNTANT: { file: "seed_academy_accountant_courses_quizzes.sql", prefix: "_accountant" },
    HR: { file: "seed_academy_hr_courses_quizzes.sql", prefix: "_hr" },
    GATE_SCANNER: { file: "seed_academy_gate_scanner_courses_quizzes.sql", prefix: "_gate_scanner" },
    PARENT: { file: "seed_academy_parent_courses_quizzes.sql", prefix: "_parent" },
};

/** Cột của temp table, đọc từ `CREATE TEMP TABLE _x_y (...)`. */
function tableColumns(sql, table) {
    const m = new RegExp(`CREATE TEMP TABLE ${table}\\s*\\(([\\s\\S]*?)\\)\\s*ON COMMIT`, "i").exec(sql);
    if (!m) throw new Error(`Không thấy CREATE TEMP TABLE ${table}`);
    // Tách theo dấu phẩy ở CẤP NGOÀI: định nghĩa cột có thể chứa CHECK(...) lồng ngoặc.
    const cols = [];
    let depth = 0, cur = "";
    for (const ch of m[1]) {
        if (ch === "(") depth++;
        else if (ch === ")") depth--;
        if (ch === "," && depth === 0) { cols.push(cur); cur = ""; continue; }
        cur += ch;
    }
    cols.push(cur);
    return cols
        .map((c) => c.trim().split(/\s+/)[0])
        .filter((c) => c && !/^(CONSTRAINT|PRIMARY|UNIQUE|CHECK|FOREIGN)$/i.test(c));
}

/**
 * Đọc mọi tuple của `INSERT INTO <table> [ (cols) ] VALUES ... ;`
 *
 * Trả về mảng object theo tên cột. Cột lấy từ danh sách trong câu INSERT nếu có
 * (file CENTER khai tường minh), ngược lại lấy từ CREATE TEMP TABLE.
 */
function readInsert(sql, table) {
    const start = new RegExp(`INSERT INTO ${table}\\s*(\\(([^)]*)\\))?\\s*VALUES`, "i").exec(sql);
    if (!start) throw new Error(`Không thấy INSERT INTO ${table}`);

    const columns = start[2]
        ? start[2].split(",").map((c) => c.trim())
        : tableColumns(sql, table);

    const rows = [];
    let i = start.index + start[0].length;
    let row = null, field = "", inStr = false;

    for (; i < sql.length; i++) {
        const ch = sql[i];
        if (inStr) {
            if (ch === "'") {
                // '' = một dấu nháy trong chuỗi, không phải kết thúc chuỗi.
                if (sql[i + 1] === "'") { field += "'"; i++; continue; }
                inStr = false;
                continue;
            }
            field += ch;
            continue;
        }
        if (ch === "'") { inStr = true; continue; }
        if (ch === "(") { row = []; field = ""; continue; }
        if (row === null) {
            // Ngoài tuple: dấu ; đóng câu INSERT.
            if (ch === ";") break;
            continue;
        }
        if (ch === ",") { row.push(cleanField(field)); field = ""; continue; }
        if (ch === ")") {
            row.push(cleanField(field));
            rows.push(Object.fromEntries(columns.map((c, k) => [c, row[k]])));
            row = null;
            continue;
        }
        field += ch;
    }
    return rows;
}

function cleanField(value) {
    const trimmed = value.trim();
    // PostgreSQL escape strings are emitted as E'...'. The tokenizer consumes
    // the quotes but leaves the E prefix in the field buffer. Decode the small
    // escape subset emitted by emit-seed.mjs so JSON payloads containing \" or
    // markdown newlines parse the same way PostgreSQL would store them.
    if (trimmed.length > 1 && trimmed[0] === "E") return decodePgEscape(trimmed.slice(1));
    return trimmed;
}

function decodePgEscape(value) {
    let out = "";
    for (let i = 0; i < value.length; i++) {
        const ch = value[i];
        if (ch !== "\\") {
            out += ch;
            continue;
        }
        const next = value[++i];
        if (next == null) {
            out += "\\";
        } else if (next === "\\") {
            out += "\\";
        } else if (next === "n") {
            out += "\n";
        } else if (next === "r") {
            out += "\r";
        } else if (next === "t") {
            out += "\t";
        } else {
            out += next;
        }
    }
    return out;
}

/**
 * Literal JSON trong seed đôi khi mang hậu tố ép kiểu (`::jsonb::text`) — nó nằm
 * NGOÀI chuỗi nên tokenizer trả về kèm. Cắt trước khi parse.
 */
const jsonOrNull = (s) => {
    if (s == null || s === "NULL" || s === "") return null;
    return JSON.parse(s.replace(/(::[a-z]+)+$/i, "").trim());
};

/**
 * Mô hình 1 role: courses[] → modules[] → lessons[], kèm questions gắn theo
 * course_slug (mỗi khoá cũ có đúng 1 bài thi 6 câu).
 */
export function parseRole(role) {
    const { file, prefix } = ROLES[role];
    const sql = readFileSync(join(SEED_DIR, file), "utf8");

    const courses = readInsert(sql, `${prefix}_courses`).map((r) => ({
        slug: r.slug,
        sortOrder: Number(r.sort_order),
        estimatedMin: Number(r.estimated_min),
        title: r.title,
        titleI18n: jsonOrNull(r.title_i18n),
        summary: r.summary,
        summaryI18n: jsonOrNull(r.summary_i18n),
        description: r.description ?? r.summary,
        descriptionI18n: jsonOrNull(r.description_i18n ?? r.summary_i18n),
        modules: [],
        questions: [],
    }));
    const byCourse = new Map(courses.map((c) => [c.slug, c]));

    for (const r of readInsert(sql, `${prefix}_modules`)) {
        const course = r.course_slug ? byCourse.get(r.course_slug) : courses[0];
        if (!course) throw new Error(`Không tìm thấy course cho module ${JSON.stringify(r)}`);
        course.modules.push({
            order: Number(r.sort_order ?? r.module_order),
            title: r.title,
            titleI18n: jsonOrNull(r.title_i18n),
            lessons: [],
        });
    }

    for (const r of readInsert(sql, `${prefix}_lessons`)) {
        const course = r.course_slug ? byCourse.get(r.course_slug) : courses[0];
        if (!course) throw new Error(`Không tìm thấy course cho lesson ${r.slug}`);
        const mod = course.modules.find((m) => m.order === Number(r.module_order));
        if (!mod) throw new Error(`Không tìm thấy module_order=${r.module_order} cho lesson ${r.slug}`);
        mod.lessons.push({
            order: Number(r.sort_order),
            slug: r.slug,
            title: r.title,
            titleI18n: jsonOrNull(r.title_i18n),
            lessonType: r.lesson_type ?? "ARTICLE",
            // File CENTER dùng tên cột content_html, các file khác rút gọn thành content.
            contentHtml: r.content_html ?? r.content,
            contentHtmlI18n: jsonOrNull(r.content_html_i18n ?? r.content_i18n),
            practicePath: r.practice_path ?? r.path,
            practiceLabel: r.practice_label ?? r.practice,
            practiceLabelI18n: jsonOrNull(r.practice_label_i18n ?? r.practice_i18n),
            durationSec: Number(r.duration_sec ?? 300),
        });
    }

    for (const r of readInsert(sql, `${prefix}_questions`)) {
        const course = r.course_slug ? byCourse.get(r.course_slug) : courses[0];
        if (!course) throw new Error(`Không tìm thấy course cho question ${r.sort_order}`);
        course.questions.push({
            moduleOrder: r.module_order == null ? null : Number(r.module_order),
            order: Number(r.sort_order),
            question: r.question,
            questionI18n: jsonOrNull(r.question_i18n),
            options: jsonOrNull(r.options_json),
            optionsI18n: jsonOrNull(r.options_i18n),
            explanation: r.explanation,
            explanationI18n: jsonOrNull(r.explanation_i18n),
        });
    }

    for (const c of courses) {
        c.modules.sort((a, b) => a.order - b.order);
        for (const m of c.modules) m.lessons.sort((a, b) => a.order - b.order);
        c.questions.sort((a, b) => a.order - b.order);
    }
    courses.sort((a, b) => a.sortOrder - b.sortOrder);
    return courses;
}

export function parseAll() {
    return Object.fromEntries(Object.keys(ROLES).map((r) => [r, parseRole(r)]));
}

// Chạy trực tiếp = in thống kê để soát nhanh.
if (process.argv[1] && import.meta.url.endsWith(process.argv[1].replace(/\\/g, "/").split("/").pop())) {
    const all = parseAll();
    for (const [role, courses] of Object.entries(all)) {
        const modules = courses.reduce((n, c) => n + c.modules.length, 0);
        const lessons = courses.reduce((n, c) => n + c.modules.reduce((k, m) => k + m.lessons.length, 0), 0);
        const questions = courses.reduce((n, c) => n + c.questions.length, 0);
        const langs = new Set();
        for (const c of courses) Object.keys(c.titleI18n ?? {}).forEach((l) => langs.add(l));
        console.log(
            `${role.padEnd(10)} courses=${courses.length} modules=${modules} lessons=${lessons} questions=${questions} langs=${[...langs].join(",")}`
        );
    }
}
