-- Phase T: thu da bam link (khong phai link huy) hoac da duoc tra loi thi coi nhu da mo.
-- Truoc day opened_at chi den tu webhook email.opened (pixel), nen domain tat Open tracking ra "mo 0, bam 4".
-- Chi dien o con trong, khong sua gia tri da co. clicked_at khong bao gio duoc dat boi link huy dang ky.
-- LEAST bo qua NULL trong PostgreSQL, nen chi mot trong hai cot co gia tri van dung.
-- So V206 lay sau V205; kiem flyway_schema_history tren prod truoc khi merge.

UPDATE crm_messages
   SET opened_at = LEAST(clicked_at, replied_at)
 WHERE opened_at IS NULL
   AND (clicked_at IS NOT NULL OR replied_at IS NOT NULL);

-- Rollback: khong the phan biet dong vua dien voi dong mo that, nen khong hoan lai. Khong anh huong gui thu hay diem
-- (diem mo = 0).
