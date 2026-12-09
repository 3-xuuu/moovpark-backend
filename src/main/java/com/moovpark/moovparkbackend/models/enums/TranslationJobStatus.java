package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời một job dịch theo yêu cầu.
 *
 * <p>{@code PARTIAL} = có field dịch được và có field hỏng (admin bấm dịch lại để làm nốt phần còn thiếu);
 * {@code FAILED} = không field nào dịch được, hoặc job bị dừng (AI service sập, backend khởi động lại giữa chừng).</p>
 */
public enum TranslationJobStatus {
    QUEUED, RUNNING, DONE, PARTIAL, FAILED;

    /** Job còn đang giữ "ổ khóa" của phạm vi (index unique ux_translation_jobs_active). */
    public boolean isActive() {
        return this == QUEUED || this == RUNNING;
    }
}
