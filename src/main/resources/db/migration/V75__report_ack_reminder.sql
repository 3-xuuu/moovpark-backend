-- V75 — Nhắc phụ huynh xác nhận "Đã xem" học bạ (docs/HOC_BA_DIEN_TU_PLAN.md §3.7g, parent_acknowledgement = REQUIRED).
--
-- Policy `reportSettings.workflow.parentAcknowledgement` = REQUIRED: phụ huynh chưa bấm "Đã xem" bản đang phát hành sau vài ngày thì
-- được nhắc MỘT lần cho mỗi bản phát hành. Cột này ghi số bản phát hành đã nhắc để job chạy lại không nhắc trùng; đính chính xong
-- phát hành bản mới (số bản đổi) thì được nhắc lại.
ALTER TABLE period_reports ADD COLUMN ack_reminded_revision INTEGER;
