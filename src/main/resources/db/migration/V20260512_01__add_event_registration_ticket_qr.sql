-- =============================================================================
-- MoovPark — Migration: ticket_code + qr_code_data + check-in fields
-- Target DB: SQL Server
--
-- WHY:
--   Khi admin approve EventRegistration → sinh ticketCode (vd "EVT-12-04823") +
--   QR base64. Email gửi link /{slug}/events/{eventId}/ticket/{ticketCode}.
--   Tại sự kiện, staff quét QR → cập nhật checkedInAt + checkedInCount.
--
--   Tại sao KHÔNG tạo bảng tickets riêng?
--   → Event single-day, không reuse như MoovPassKey (multi-day, shelf-life).
--     EventRegistration đã có sẵn customerName/phone/numberOfPeople/eventId →
--     gắn 4 cột này vào là đủ. Tránh JOIN không cần thiết.
-- =============================================================================

ALTER TABLE event_registrations
    ADD ticket_code        VARCHAR(20)     NULL,
        qr_code_data       NVARCHAR(MAX)   NULL,
        checked_in_at      DATETIME2       NULL,
        checked_in_count   INT             NOT NULL DEFAULT 0;
GO

-- Hot path: scan QR → lookup theo ticket_code. Unique để 1 mã chỉ map 1 registration.
-- Filter `WHERE ticket_code IS NOT NULL` cho phép nhiều record có null (chưa approve).
CREATE UNIQUE INDEX UX_event_reg_ticket_code
    ON event_registrations(ticket_code)
    WHERE ticket_code IS NOT NULL;
GO

-- Sanity: checked_in_count không vượt quá số người đã đăng ký.
ALTER TABLE event_registrations
    ADD CONSTRAINT CK_event_reg_checkin_count
        CHECK (checked_in_count >= 0 AND checked_in_count <= number_of_people);
GO

-- ROLLBACK
-- DROP INDEX UX_event_reg_ticket_code ON event_registrations;
-- ALTER TABLE event_registrations DROP CONSTRAINT CK_event_reg_checkin_count;
-- ALTER TABLE event_registrations DROP COLUMN ticket_code, qr_code_data, checked_in_at, checked_in_count;
