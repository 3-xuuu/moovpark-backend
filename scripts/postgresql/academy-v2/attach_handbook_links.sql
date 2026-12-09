-- Gắn link tải sổ tay PDF vào mô tả khoá học để người học thấy ngay trên
-- trang khoá, không phụ thuộc bản deploy frontend.
BEGIN;

CREATE TEMP TABLE _academy_handbook_links (
    slug TEXT PRIMARY KEY,
    url TEXT NOT NULL
) ON COMMIT DROP;

INSERT INTO _academy_handbook_links (slug, url) VALUES
    ('moovpark-operations-academy', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-operations-academy.pdf'),
    ('moovpark-partner-branch-operations', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-partner-branch-operations.pdf'),
    ('moovpark-for-parent', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-parent.pdf'),
    ('moovpark-for-teacher', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-teacher.pdf'),
    ('moovpark-for-reception', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-reception.pdf'),
    ('moovpark-for-academic', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-academic.pdf'),
    ('moovpark-for-sales', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-sales.pdf'),
    ('moovpark-for-accountant', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-accountant.pdf'),
    ('moovpark-for-hr', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-hr.pdf'),
    ('moovpark-for-gate-scanner', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-gate-scanner.pdf'),
    ('moovpark-for-cashier', 'https://storage.googleapis.com/moovpark-media/web/academy-handbooks/moovpark-for-cashier.pdf');

UPDATE academy_courses course
SET description_i18n = (
    SELECT jsonb_object_agg(
        lang,
        to_jsonb(
            (course.description_i18n::jsonb ->> lang)
            || E'\n\n<p><strong>'
            || CASE lang
                WHEN 'vi' THEN 'Sổ tay PDF'
                WHEN 'en' THEN 'PDF handbook'
                WHEN 'zh' THEN 'PDF 手册'
                WHEN 'th' THEN 'คู่มือ PDF'
                WHEN 'id' THEN 'Buku panduan PDF'
                WHEN 'ms' THEN 'Buku panduan PDF'
                WHEN 'fr' THEN 'Manuel PDF'
                WHEN 'es' THEN 'Manual PDF'
            END
            || ':</strong> <a href="' || link.url || '">'
            || CASE lang
                WHEN 'vi' THEN 'Tải sổ tay vai trò'
                WHEN 'en' THEN 'Download the role handbook'
                WHEN 'zh' THEN '下载角色手册'
                WHEN 'th' THEN 'ดาวน์โหลดคู่มือบทบาท'
                WHEN 'id' THEN 'Unduh buku panduan peran'
                WHEN 'ms' THEN 'Muat turun buku panduan peranan'
                WHEN 'fr' THEN 'Télécharger le manuel du rôle'
                WHEN 'es' THEN 'Descargar el manual del rol'
            END
            || '</a></p>'
        )
    )
    FROM unnest(ARRAY['vi','en','zh','th','id','ms','fr','es']) AS lang
)
FROM _academy_handbook_links link
WHERE course.slug = link.slug
  AND course.description_i18n::text NOT LIKE '%academy-handbooks%';

COMMIT;
