param(
    [string]$CoursesDoc = "../../../docs/ACADEMY_CENTER_COURSES.md",
    [string]$QuizzesDoc = "../../../docs/ACADEMY_CENTER_QUIZZES.md",
    [string]$OutputFile = "seed_academy_center_courses_quizzes.sql"
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Resolve-InputPath([string]$Path) {
    if ([System.IO.Path]::IsPathRooted($Path)) { return $Path }
    return [System.IO.Path]::GetFullPath((Join-Path $scriptDir $Path))
}

function Sql-Literal([AllowNull()][string]$Value) {
    if ($null -eq $Value) { return "NULL" }
    return "'" + $Value.Replace("'", "''") + "'"
}

function Clean-Inline([AllowNull()][string]$Value) {
    if ($null -eq $Value) { return $null }
    return $Value.Trim().Replace("**", "").Replace("*", "").Replace([string][char]96, "").Replace("✅", "").Trim()
}

function Read-Meta([string]$Section, [string]$Name) {
    $escaped = [regex]::Escape($Name)
    $match = [regex]::Match($Section, "(?m)^\|\s*$escaped\s*\|\s*(.*?)\s*\|\s*$")
    if (-not $match.Success) { return $null }
    return (Clean-Inline $match.Groups[1].Value)
}

function Slice-Sections([string]$Text, [string]$HeadingPattern) {
    $matches = [regex]::Matches($Text, $HeadingPattern, [Text.RegularExpressions.RegexOptions]::Multiline)
    $result = @()
    for ($i = 0; $i -lt $matches.Count; $i++) {
        $start = $matches[$i].Index
        $end = if ($i + 1 -lt $matches.Count) { $matches[$i + 1].Index } else { $Text.Length }
        $result += [pscustomobject]@{
            Match = $matches[$i]
            Text = $Text.Substring($start, $end - $start)
        }
    }
    return $result
}

$coursesPath = Resolve-InputPath $CoursesDoc
$quizzesPath = Resolve-InputPath $QuizzesDoc
$outputPath = if ([System.IO.Path]::IsPathRooted($OutputFile)) {
    $OutputFile
} else {
    Join-Path $scriptDir $OutputFile
}

$coursesText = [System.IO.File]::ReadAllText($coursesPath)
$quizzesText = [System.IO.File]::ReadAllText($quizzesPath)

$courses = @()
$modules = @()
$lessons = @()

foreach ($courseSection in (Slice-Sections $coursesText '^# KHOÁ (\d+) — (.+)$')) {
    $courseNo = [int]$courseSection.Match.Groups[1].Value
    $title = Clean-Inline $courseSection.Match.Groups[2].Value
    $slug = Read-Meta $courseSection.Text "Slug"
    $summary = Read-Meta $courseSection.Text "Tóm tắt"
    $description = Read-Meta $courseSection.Text "Mô tả"
    $levelText = Read-Meta $courseSection.Text "Cấp độ"
    $levelMatch = [regex]::Match($levelText, '\(([A-Z_]+)\)')
    $level = if ($levelMatch.Success) { $levelMatch.Groups[1].Value } else { "BEGINNER" }
    $sortOrder = [int](Read-Meta $courseSection.Text "Thứ tự")
    $courseMinutes = 0
    $courseLessons = 0

    foreach ($moduleSection in (Slice-Sections $courseSection.Text '^### Chương (\d+) — (.+)$')) {
        $moduleOrder = [int]$moduleSection.Match.Groups[1].Value
        $moduleTitle = Clean-Inline $moduleSection.Match.Groups[2].Value
        $modules += [pscustomobject]@{
            CourseNo = $courseNo
            CourseSlug = $slug
            SortOrder = $moduleOrder
            Title = $moduleTitle
        }

        foreach ($lessonSection in (Slice-Sections $moduleSection.Text '^\*\*Bài (\d+)\.(\d+) · (.+)\*\*$')) {
            $lessonOrder = [int]$lessonSection.Match.Groups[2].Value
            $lessonTitle = Clean-Inline $lessonSection.Match.Groups[3].Value
            $typeMatch = [regex]::Match(
                $lessonSection.Text,
                '(?m)^\|\s*Loại\s*\|\s*([A-Z_]+)\s*·\s*\*\*(\d+)\s+phút\*\*\s*·\s*slug\s+`([^`]+)`\s*\|\s*$'
            )
            if (-not $typeMatch.Success) {
                throw "Không đọc được metadata bài '$lessonTitle'."
            }

            $durationMinutes = [int]$typeMatch.Groups[2].Value
            $lessonSlug = $typeMatch.Groups[3].Value
            $contentMatch = [regex]::Match($lessonSection.Text, '(?ms)```markdown\s*\r?\n(.*?)\r?\n```')
            if (-not $contentMatch.Success) {
                throw "Không đọc được markdown bài '$lessonTitle'."
            }

            $practicePath = Read-Meta $lessonSection.Text "Đường dẫn thực hành"
            $practiceLabel = Read-Meta $lessonSection.Text "Nhãn thực hành"

            # Không có video_url/file trong tài liệu nguồn, nên seed dạng ARTICLE.
            # Khi upload video trong admin, service sẽ đổi lesson_type sang VIDEO.
            $lessons += [pscustomobject]@{
                CourseNo = $courseNo
                CourseSlug = $slug
                ModuleOrder = $moduleOrder
                SortOrder = $lessonOrder
                Slug = $lessonSlug
                Title = $lessonTitle
                LessonType = "ARTICLE"
                Content = $contentMatch.Groups[1].Value.Trim()
                PracticePath = $practicePath
                PracticeLabel = $practiceLabel
                DurationSec = $durationMinutes * 60
            }
            $courseMinutes += $durationMinutes
            $courseLessons++
        }
    }

    $courses += [pscustomobject]@{
        CourseNo = $courseNo
        Slug = $slug
        Title = $title
        Summary = $summary
        Description = $description
        Level = $level
        SortOrder = $sortOrder
        EstimatedMin = $courseMinutes
        LessonCount = $courseLessons
    }
}

$questions = @()
foreach ($quizSection in (Slice-Sections $quizzesText '^# ĐỀ (\d+) — (.+)$')) {
    $courseNo = [int]$quizSection.Match.Groups[1].Value
    $course = $courses | Where-Object CourseNo -eq $courseNo | Select-Object -First 1
    if ($null -eq $course) { throw "Không tìm thấy khoá tương ứng với đề $courseNo." }

    foreach ($questionSection in (Slice-Sections $quizSection.Text '^\*\*Câu (\d+)\.\*\* (.+)$')) {
        $sortOrder = [int]$questionSection.Match.Groups[1].Value
        $questionText = Clean-Inline $questionSection.Match.Groups[2].Value
        $options = @()
        foreach ($line in ($questionSection.Text -split "`r?`n")) {
            $optionMatch = [regex]::Match($line, '^- ([A-Z])\. (.+)$')
            if (-not $optionMatch.Success) { continue }
            $rawOption = $optionMatch.Groups[2].Value
            $options += [ordered]@{
                key = $optionMatch.Groups[1].Value
                text = Clean-Inline $rawOption
                correct = $rawOption.Contains("✅")
            }
        }
        if ($options.Count -lt 2 -or -not ($options.correct -contains $true)) {
            throw "Đáp án không hợp lệ ở đề $courseNo, câu $sortOrder."
        }

        $explanationMatch = [regex]::Match($questionSection.Text, '(?m)^\*Giải thích:\*\s*(.+)$')
        $explanation = if ($explanationMatch.Success) { Clean-Inline $explanationMatch.Groups[1].Value } else { $null }
        $optionsJson = ConvertTo-Json -InputObject $options -Compress -Depth 5

        $questions += [pscustomobject]@{
            CourseNo = $courseNo
            CourseSlug = $course.Slug
            SortOrder = $sortOrder
            Question = $questionText
            OptionsJson = $optionsJson
            Explanation = $explanation
        }
    }
}

if ($courses.Count -ne 6 -or $modules.Count -ne 12 -or $lessons.Count -ne 23) {
    throw "Sai số lượng nội dung: courses=$($courses.Count), modules=$($modules.Count), lessons=$($lessons.Count)."
}
if ($questions.Count -ne 58) {
    throw "Sai số câu quiz: expected=58, actual=$($questions.Count)."
}

$sql = [Text.StringBuilder]::new()
[void]$sql.AppendLine("-- Generated from docs/ACADEMY_CENTER_COURSES.md and docs/ACADEMY_CENTER_QUIZZES.md")
[void]$sql.AppendLine("-- PostgreSQL / idempotent non-destructive upsert")
[void]$sql.AppendLine("-- Requires Flyway migrations through V20260811_02.")
[void]$sql.AppendLine("-- The six courses are published for CENTER by default; change TRUE to FALSE below for draft mode.")
[void]$sql.AppendLine()
[void]$sql.AppendLine("BEGIN;")
[void]$sql.AppendLine()
[void]$sql.AppendLine("DO `$guard`$")
[void]$sql.AppendLine("BEGIN")
[void]$sql.AppendLine("    IF to_regclass('academy_courses') IS NULL")
[void]$sql.AppendLine("       OR to_regclass('academy_quiz_questions') IS NULL THEN")
[void]$sql.AppendLine("        RAISE EXCEPTION 'Academy tables are missing. Run Flyway migrations first.';")
[void]$sql.AppendLine("    END IF;")
[void]$sql.AppendLine("    IF NOT EXISTS (")
[void]$sql.AppendLine("        SELECT 1 FROM information_schema.columns")
[void]$sql.AppendLine("        WHERE table_schema = current_schema()")
[void]$sql.AppendLine("          AND table_name = 'academy_quiz_questions'")
[void]$sql.AppendLine("          AND column_name = 'options_i18n'")
[void]$sql.AppendLine("    ) THEN")
[void]$sql.AppendLine("        RAISE EXCEPTION 'academy_quiz_questions.options_i18n is missing. Run V20260811_02.';")
[void]$sql.AppendLine("    END IF;")
[void]$sql.AppendLine("END")
[void]$sql.AppendLine("`$guard`$;")
[void]$sql.AppendLine()

[void]$sql.AppendLine("CREATE TEMP TABLE _academy_seed_courses (")
[void]$sql.AppendLine("    slug TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT, description TEXT,")
[void]$sql.AppendLine("    level TEXT NOT NULL, sort_order INTEGER NOT NULL, estimated_min INTEGER NOT NULL,")
[void]$sql.AppendLine("    lesson_count INTEGER NOT NULL, publish BOOLEAN NOT NULL")
[void]$sql.AppendLine(") ON COMMIT DROP;")
[void]$sql.AppendLine("INSERT INTO _academy_seed_courses VALUES")
for ($i = 0; $i -lt $courses.Count; $i++) {
    $c = $courses[$i]
    $suffix = if ($i + 1 -lt $courses.Count) { "," } else { ";" }
    [void]$sql.AppendLine("    ($(Sql-Literal $c.Slug), $(Sql-Literal $c.Title), $(Sql-Literal $c.Summary), $(Sql-Literal $c.Description), $(Sql-Literal $c.Level), $($c.SortOrder), $($c.EstimatedMin), $($c.LessonCount), TRUE)$suffix")
}
[void]$sql.AppendLine()
[void]$sql.AppendLine("INSERT INTO academy_courses AS existing (")
[void]$sql.AppendLine("    slug, title, title_i18n, summary, summary_i18n, description, description_i18n,")
[void]$sql.AppendLine("    audience_roles, level, source_lang, partner_id, is_published, is_mandatory,")
[void]$sql.AppendLine("    estimated_min, lesson_count, sort_order, access_mode, created_at, updated_at")
[void]$sql.AppendLine(")")
[void]$sql.AppendLine("SELECT slug, title, jsonb_build_object('vi', title)::text,")
[void]$sql.AppendLine("       summary, jsonb_build_object('vi', summary)::text,")
[void]$sql.AppendLine("       description, jsonb_build_object('vi', description)::text,")
[void]$sql.AppendLine("       'CENTER', level, 'vi', NULL, publish, FALSE,")
[void]$sql.AppendLine("       estimated_min, lesson_count, sort_order, 'ROLE_LOCKED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_courses")
[void]$sql.AppendLine("ON CONFLICT (slug) DO UPDATE SET")
[void]$sql.AppendLine("    title = EXCLUDED.title,")
[void]$sql.AppendLine("    title_i18n = (COALESCE(NULLIF(existing.title_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.title))::text,")
[void]$sql.AppendLine("    summary = EXCLUDED.summary,")
[void]$sql.AppendLine("    summary_i18n = (COALESCE(NULLIF(existing.summary_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.summary))::text,")
[void]$sql.AppendLine("    description = EXCLUDED.description,")
[void]$sql.AppendLine("    description_i18n = (COALESCE(NULLIF(existing.description_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.description))::text,")
[void]$sql.AppendLine("    audience_roles = 'CENTER', level = EXCLUDED.level, source_lang = 'vi',")
[void]$sql.AppendLine("    partner_id = NULL, is_published = EXCLUDED.is_published, is_mandatory = FALSE,")
[void]$sql.AppendLine("    estimated_min = EXCLUDED.estimated_min, lesson_count = EXCLUDED.lesson_count,")
[void]$sql.AppendLine("    sort_order = EXCLUDED.sort_order, access_mode = 'ROLE_LOCKED', updated_at = CURRENT_TIMESTAMP;")
[void]$sql.AppendLine()

[void]$sql.AppendLine("CREATE TEMP TABLE _academy_seed_modules (")
[void]$sql.AppendLine("    course_slug TEXT NOT NULL, sort_order INTEGER NOT NULL, title TEXT NOT NULL")
[void]$sql.AppendLine(") ON COMMIT DROP;")
[void]$sql.AppendLine("INSERT INTO _academy_seed_modules VALUES")
for ($i = 0; $i -lt $modules.Count; $i++) {
    $m = $modules[$i]
    $suffix = if ($i + 1 -lt $modules.Count) { "," } else { ";" }
    [void]$sql.AppendLine("    ($(Sql-Literal $m.CourseSlug), $($m.SortOrder), $(Sql-Literal $m.Title))$suffix")
}
[void]$sql.AppendLine()
[void]$sql.AppendLine("UPDATE academy_modules AS module SET")
[void]$sql.AppendLine("    title = seed.title,")
[void]$sql.AppendLine("    title_i18n = (COALESCE(NULLIF(module.title_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', seed.title))::text,")
[void]$sql.AppendLine("    updated_at = CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_modules seed")
[void]$sql.AppendLine("JOIN academy_courses course ON course.slug = seed.course_slug")
[void]$sql.AppendLine("WHERE module.id = (")
[void]$sql.AppendLine("    SELECT candidate.id FROM academy_modules candidate")
[void]$sql.AppendLine("    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.sort_order")
[void]$sql.AppendLine("    ORDER BY candidate.id LIMIT 1")
[void]$sql.AppendLine(");")
[void]$sql.AppendLine("INSERT INTO academy_modules (course_id, title, title_i18n, sort_order, created_at, updated_at)")
[void]$sql.AppendLine("SELECT course.id, seed.title, jsonb_build_object('vi', seed.title)::text,")
[void]$sql.AppendLine("       seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_modules seed")
[void]$sql.AppendLine("JOIN academy_courses course ON course.slug = seed.course_slug")
[void]$sql.AppendLine("WHERE NOT EXISTS (")
[void]$sql.AppendLine("    SELECT 1 FROM academy_modules module")
[void]$sql.AppendLine("    WHERE module.course_id = course.id AND module.sort_order = seed.sort_order")
[void]$sql.AppendLine(");")
[void]$sql.AppendLine()

[void]$sql.AppendLine("CREATE TEMP TABLE _academy_seed_lessons (")
[void]$sql.AppendLine("    course_slug TEXT NOT NULL, module_order INTEGER NOT NULL, sort_order INTEGER NOT NULL,")
[void]$sql.AppendLine("    slug TEXT NOT NULL, title TEXT NOT NULL, lesson_type TEXT NOT NULL, content_html TEXT NOT NULL,")
[void]$sql.AppendLine("    practice_path TEXT, practice_label TEXT, duration_sec INTEGER NOT NULL")
[void]$sql.AppendLine(") ON COMMIT DROP;")
[void]$sql.AppendLine("INSERT INTO _academy_seed_lessons VALUES")
for ($i = 0; $i -lt $lessons.Count; $i++) {
    $l = $lessons[$i]
    $suffix = if ($i + 1 -lt $lessons.Count) { "," } else { ";" }
    [void]$sql.AppendLine("    ($(Sql-Literal $l.CourseSlug), $($l.ModuleOrder), $($l.SortOrder), $(Sql-Literal $l.Slug), $(Sql-Literal $l.Title), $(Sql-Literal $l.LessonType), $(Sql-Literal $l.Content), $(Sql-Literal $l.PracticePath), $(Sql-Literal $l.PracticeLabel), $($l.DurationSec))$suffix")
}
[void]$sql.AppendLine()
[void]$sql.AppendLine("INSERT INTO academy_lessons AS existing (")
[void]$sql.AppendLine("    module_id, slug, title, title_i18n, lesson_type, content_html, content_html_i18n,")
[void]$sql.AppendLine("    video_url, attachment_id, practice_path, practice_label, practice_label_i18n,")
[void]$sql.AppendLine("    duration_sec, is_free_preview, sort_order, created_at, updated_at")
[void]$sql.AppendLine(")")
[void]$sql.AppendLine("SELECT module.id, seed.slug, seed.title, jsonb_build_object('vi', seed.title)::text,")
[void]$sql.AppendLine("       seed.lesson_type, seed.content_html, jsonb_build_object('vi', seed.content_html)::text,")
[void]$sql.AppendLine("       NULL, NULL, seed.practice_path, seed.practice_label,")
[void]$sql.AppendLine("       CASE WHEN seed.practice_label IS NULL THEN NULL ELSE jsonb_build_object('vi', seed.practice_label)::text END,")
[void]$sql.AppendLine("       seed.duration_sec, FALSE, seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_lessons seed")
[void]$sql.AppendLine("JOIN academy_courses course ON course.slug = seed.course_slug")
[void]$sql.AppendLine("JOIN academy_modules module ON module.id = (")
[void]$sql.AppendLine("    SELECT candidate.id FROM academy_modules candidate")
[void]$sql.AppendLine("    WHERE candidate.course_id = course.id AND candidate.sort_order = seed.module_order")
[void]$sql.AppendLine("    ORDER BY candidate.id LIMIT 1")
[void]$sql.AppendLine(")")
[void]$sql.AppendLine("ON CONFLICT (module_id, slug) DO UPDATE SET")
[void]$sql.AppendLine("    title = EXCLUDED.title,")
[void]$sql.AppendLine("    title_i18n = (COALESCE(NULLIF(existing.title_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.title))::text,")
[void]$sql.AppendLine("    lesson_type = EXCLUDED.lesson_type, content_html = EXCLUDED.content_html,")
[void]$sql.AppendLine("    content_html_i18n = (COALESCE(NULLIF(existing.content_html_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.content_html))::text,")
[void]$sql.AppendLine("    practice_path = EXCLUDED.practice_path, practice_label = EXCLUDED.practice_label,")
[void]$sql.AppendLine("    practice_label_i18n = CASE WHEN EXCLUDED.practice_label IS NULL THEN existing.practice_label_i18n")
[void]$sql.AppendLine("        ELSE (COALESCE(NULLIF(existing.practice_label_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', EXCLUDED.practice_label))::text END,")
[void]$sql.AppendLine("    duration_sec = EXCLUDED.duration_sec, sort_order = EXCLUDED.sort_order, updated_at = CURRENT_TIMESTAMP;")
[void]$sql.AppendLine()

[void]$sql.AppendLine("INSERT INTO academy_quizzes AS existing (lesson_id, course_id, pass_score, max_attempts, created_at, updated_at)")
[void]$sql.AppendLine("SELECT NULL, course.id, 70, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM academy_courses course")
[void]$sql.AppendLine("JOIN _academy_seed_courses seed ON seed.slug = course.slug")
[void]$sql.AppendLine("ON CONFLICT (course_id) DO UPDATE SET")
[void]$sql.AppendLine("    lesson_id = NULL, pass_score = 70, max_attempts = 0, updated_at = CURRENT_TIMESTAMP;")
[void]$sql.AppendLine()

[void]$sql.AppendLine("CREATE TEMP TABLE _academy_seed_questions (")
[void]$sql.AppendLine("    course_slug TEXT NOT NULL, sort_order INTEGER NOT NULL, question TEXT NOT NULL,")
[void]$sql.AppendLine("    options_json JSONB NOT NULL, explanation TEXT, options_i18n JSONB NOT NULL")
[void]$sql.AppendLine(") ON COMMIT DROP;")
[void]$sql.AppendLine("INSERT INTO _academy_seed_questions (course_slug, sort_order, question, options_json, explanation, options_i18n) VALUES")
for ($i = 0; $i -lt $questions.Count; $i++) {
    $q = $questions[$i]
    $optionsI18n = [ordered]@{}
    foreach ($option in ($q.OptionsJson | ConvertFrom-Json)) {
        $optionsI18n["option.$($option.key)"] = [ordered]@{ vi = $option.text }
    }
    $optionsI18nJson = ConvertTo-Json -InputObject $optionsI18n -Compress -Depth 5
    $suffix = if ($i + 1 -lt $questions.Count) { "," } else { ";" }
    [void]$sql.AppendLine("    ($(Sql-Literal $q.CourseSlug), $($q.SortOrder), $(Sql-Literal $q.Question), $(Sql-Literal $q.OptionsJson)::jsonb, $(Sql-Literal $q.Explanation), $(Sql-Literal $optionsI18nJson)::jsonb)$suffix")
}
[void]$sql.AppendLine()
[void]$sql.AppendLine("UPDATE academy_quiz_questions AS question SET")
[void]$sql.AppendLine("    question = seed.question,")
[void]$sql.AppendLine("    question_i18n = (COALESCE(NULLIF(question.question_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', seed.question))::text,")
[void]$sql.AppendLine("    options_json = seed.options_json::text,")
[void]$sql.AppendLine("    options_i18n = (")
[void]$sql.AppendLine("        SELECT jsonb_object_agg(keys.key,")
[void]$sql.AppendLine("            COALESCE(COALESCE(NULLIF(question.options_i18n, ''), '{}')::jsonb -> keys.key, '{}')")
[void]$sql.AppendLine("            || COALESCE(seed.options_i18n -> keys.key, '{}'))::text")
[void]$sql.AppendLine("        FROM jsonb_object_keys(COALESCE(NULLIF(question.options_i18n, ''), '{}')::jsonb || seed.options_i18n) AS keys(key)")
[void]$sql.AppendLine("    ),")
[void]$sql.AppendLine("    explanation = seed.explanation,")
[void]$sql.AppendLine("    explanation_i18n = CASE WHEN seed.explanation IS NULL THEN question.explanation_i18n")
[void]$sql.AppendLine("        ELSE (COALESCE(NULLIF(question.explanation_i18n, ''), '{}')::jsonb || jsonb_build_object('vi', seed.explanation))::text END,")
[void]$sql.AppendLine("    updated_at = CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_questions seed")
[void]$sql.AppendLine("JOIN academy_courses course ON course.slug = seed.course_slug")
[void]$sql.AppendLine("JOIN academy_quizzes quiz ON quiz.course_id = course.id")
[void]$sql.AppendLine("WHERE question.id = (")
[void]$sql.AppendLine("    SELECT candidate.id FROM academy_quiz_questions candidate")
[void]$sql.AppendLine("    WHERE candidate.quiz_id = quiz.id AND candidate.sort_order = seed.sort_order")
[void]$sql.AppendLine("    ORDER BY candidate.id LIMIT 1")
[void]$sql.AppendLine(");")
[void]$sql.AppendLine("INSERT INTO academy_quiz_questions (")
[void]$sql.AppendLine("    quiz_id, question, question_i18n, options_json, options_i18n,")
[void]$sql.AppendLine("    explanation, explanation_i18n, sort_order, created_at, updated_at")
[void]$sql.AppendLine(")")
[void]$sql.AppendLine("SELECT quiz.id, seed.question, jsonb_build_object('vi', seed.question)::text,")
[void]$sql.AppendLine("       seed.options_json::text, seed.options_i18n::text, seed.explanation,")
[void]$sql.AppendLine("       CASE WHEN seed.explanation IS NULL THEN NULL ELSE jsonb_build_object('vi', seed.explanation)::text END,")
[void]$sql.AppendLine("       seed.sort_order, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP")
[void]$sql.AppendLine("FROM _academy_seed_questions seed")
[void]$sql.AppendLine("JOIN academy_courses course ON course.slug = seed.course_slug")
[void]$sql.AppendLine("JOIN academy_quizzes quiz ON quiz.course_id = course.id")
[void]$sql.AppendLine("WHERE NOT EXISTS (")
[void]$sql.AppendLine("    SELECT 1 FROM academy_quiz_questions question")
[void]$sql.AppendLine("    WHERE question.quiz_id = quiz.id AND question.sort_order = seed.sort_order")
[void]$sql.AppendLine(");")
[void]$sql.AppendLine()

[void]$sql.AppendLine("DO `$verify`$")
[void]$sql.AppendLine("DECLARE")
[void]$sql.AppendLine("    actual_courses INTEGER;")
[void]$sql.AppendLine("    actual_modules INTEGER;")
[void]$sql.AppendLine("    actual_lessons INTEGER;")
[void]$sql.AppendLine("    actual_quizzes INTEGER;")
[void]$sql.AppendLine("    actual_questions INTEGER;")
[void]$sql.AppendLine("    invalid_i18n INTEGER;")
[void]$sql.AppendLine("BEGIN")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO actual_courses FROM academy_courses course JOIN _academy_seed_courses seed ON seed.slug = course.slug;")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO actual_modules FROM academy_modules module JOIN academy_courses course ON course.id = module.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug;")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO actual_lessons FROM academy_lessons lesson JOIN academy_modules module ON module.id = lesson.module_id JOIN academy_courses course ON course.id = module.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug;")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO actual_quizzes FROM academy_quizzes quiz JOIN academy_courses course ON course.id = quiz.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug WHERE quiz.lesson_id IS NULL;")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO actual_questions FROM academy_quiz_questions question JOIN academy_quizzes quiz ON quiz.id = question.quiz_id JOIN academy_courses course ON course.id = quiz.course_id JOIN _academy_seed_courses seed ON seed.slug = course.slug;")
[void]$sql.AppendLine("    SELECT COUNT(*) INTO invalid_i18n FROM (")
[void]$sql.AppendLine("        SELECT 'course:' || course.id AS ref")
[void]$sql.AppendLine("        FROM academy_courses course")
[void]$sql.AppendLine("        JOIN _academy_seed_courses seed ON seed.slug = course.slug")
[void]$sql.AppendLine("        WHERE NOT (COALESCE(NULLIF(course.title_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("           OR NOT (COALESCE(NULLIF(course.summary_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("           OR NOT (COALESCE(NULLIF(course.description_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("        UNION ALL")
[void]$sql.AppendLine("        SELECT 'module:' || module.id")
[void]$sql.AppendLine("        FROM academy_modules module")
[void]$sql.AppendLine("        JOIN academy_courses course ON course.id = module.course_id")
[void]$sql.AppendLine("        JOIN _academy_seed_courses seed ON seed.slug = course.slug")
[void]$sql.AppendLine("        JOIN _academy_seed_modules seeded_module ON seeded_module.course_slug = course.slug AND seeded_module.sort_order = module.sort_order")
[void]$sql.AppendLine("        WHERE NOT (COALESCE(NULLIF(module.title_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("        UNION ALL")
[void]$sql.AppendLine("        SELECT 'lesson:' || lesson.id")
[void]$sql.AppendLine("        FROM academy_lessons lesson")
[void]$sql.AppendLine("        JOIN academy_modules module ON module.id = lesson.module_id")
[void]$sql.AppendLine("        JOIN academy_courses course ON course.id = module.course_id")
[void]$sql.AppendLine("        JOIN _academy_seed_courses seed ON seed.slug = course.slug")
[void]$sql.AppendLine("        JOIN _academy_seed_lessons seeded_lesson ON seeded_lesson.course_slug = course.slug AND seeded_lesson.module_order = module.sort_order AND seeded_lesson.slug = lesson.slug")
[void]$sql.AppendLine("        WHERE NOT (COALESCE(NULLIF(lesson.title_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("           OR NOT (COALESCE(NULLIF(lesson.content_html_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("           OR (lesson.practice_label IS NOT NULL AND NOT (COALESCE(NULLIF(lesson.practice_label_i18n, ''), '{}')::jsonb ? 'vi'))")
[void]$sql.AppendLine("        UNION ALL")
[void]$sql.AppendLine("        SELECT 'question:' || question.id")
[void]$sql.AppendLine("        FROM academy_quiz_questions question")
[void]$sql.AppendLine("        JOIN academy_quizzes quiz ON quiz.id = question.quiz_id")
[void]$sql.AppendLine("        JOIN academy_courses course ON course.id = quiz.course_id")
[void]$sql.AppendLine("        JOIN _academy_seed_courses seed ON seed.slug = course.slug")
[void]$sql.AppendLine("        JOIN _academy_seed_questions seeded_question ON seeded_question.course_slug = course.slug AND seeded_question.sort_order = question.sort_order")
[void]$sql.AppendLine("        WHERE NOT (COALESCE(NULLIF(question.question_i18n, ''), '{}')::jsonb ? 'vi')")
[void]$sql.AppendLine("           OR (question.explanation IS NOT NULL AND NOT (COALESCE(NULLIF(question.explanation_i18n, ''), '{}')::jsonb ? 'vi'))")
[void]$sql.AppendLine("           OR EXISTS (")
[void]$sql.AppendLine("               SELECT 1 FROM jsonb_array_elements(question.options_json::jsonb) option")
[void]$sql.AppendLine("               WHERE NOT (COALESCE(NULLIF(question.options_i18n, ''), '{}')::jsonb ? ('option.' || option->>'key'))")
[void]$sql.AppendLine("                  OR NOT ((COALESCE(NULLIF(question.options_i18n, ''), '{}')::jsonb -> ('option.' || option->>'key')) ? 'vi')")
[void]$sql.AppendLine("           )")
[void]$sql.AppendLine("    ) invalid;")
[void]$sql.AppendLine("    IF actual_courses <> 6 OR actual_modules < 12 OR actual_lessons < 23")
[void]$sql.AppendLine("       OR actual_quizzes <> 6 OR actual_questions < 58 OR invalid_i18n <> 0 THEN")
[void]$sql.AppendLine("        RAISE EXCEPTION 'Academy seed verification failed: courses=%, modules=%, lessons=%, final_quizzes=%, questions=%, invalid_i18n=%',")
[void]$sql.AppendLine("            actual_courses, actual_modules, actual_lessons, actual_quizzes, actual_questions, invalid_i18n;")
[void]$sql.AppendLine("    END IF;")
[void]$sql.AppendLine("    RAISE NOTICE 'Academy CENTER seed OK: % courses, % modules, % lessons, % final quizzes, % questions.',")
[void]$sql.AppendLine("        actual_courses, actual_modules, actual_lessons, actual_quizzes, actual_questions;")
[void]$sql.AppendLine("END")
[void]$sql.AppendLine("`$verify`$;")
[void]$sql.AppendLine()
[void]$sql.AppendLine("COMMIT;")

[System.IO.File]::WriteAllText($outputPath, $sql.ToString(), [Text.UTF8Encoding]::new($false))
Write-Host "Generated $outputPath"
Write-Host "courses=$($courses.Count), modules=$($modules.Count), lessons=$($lessons.Count), questions=$($questions.Count)"
