package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái kanban của 1 JobApplication.
 * NEW → SCREENING → INTERVIEW → OFFER → HIRED (terminal) | REJECTED (terminal, từ bất kỳ đâu).
 */
public enum ApplicationStage {
    NEW,
    SCREENING,
    INTERVIEW,
    OFFER,
    HIRED,
    REJECTED;

    public boolean isTerminal() {
        return this == HIRED || this == REJECTED;
    }

    /**
     * Trung tâm thấy SĐT/email ứng viên từ vòng Đề nghị (OFFER) và sau khi Hired. NEW/SCREENING/INTERVIEW che để không gọi thẳng
     * ứng viên rồi tuyển ngoài hệ thống, né phí Talent (TALENT_PLAN B2, HOLE-2); phỏng vấn đã chạy trong phòng video của Talent nên
     * không cần liên hệ riêng. REJECTED cũng che: từ chối rồi liên hệ riêng là cùng một đường né phí.
     */
    public boolean revealsContact() {
        return this == OFFER || this == HIRED;
    }
}
