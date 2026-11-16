-- TC-B-05: người giám hộ có thể chọn tín dụng học phí khi trung tâm hủy lớp (thêm vào TRANSFER, REFUND).
ALTER TABLE class_cancellation_choices DROP CONSTRAINT IF EXISTS class_cancellation_choices_choice_check;
ALTER TABLE class_cancellation_choices ADD CONSTRAINT class_cancellation_choices_choice_check
    CHECK (choice IN ('TRANSFER','REFUND','CREDIT'));
