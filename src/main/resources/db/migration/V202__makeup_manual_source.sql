-- UAT 5.2.4: học vụ được cấp tay quyền học bù khi đơn nghỉ gửi sát buổi.
ALTER TABLE makeup_rights DROP CONSTRAINT IF EXISTS ck_makeup_rights_source;
ALTER TABLE makeup_rights ADD CONSTRAINT ck_makeup_rights_source
    CHECK (source IN ('EXCUSED_ABSENCE', 'CENTER_CANCELLED', 'MANUAL'));
