package com.moovpark.moovparkbackend.models.enums;

/** Lý do đóng một lượt chuỗi. CONSENT = khách rút/chưa có đồng ý nhận thư tự động (Phase 7b). */
public enum CrmSequenceCloseReason {
    COMPLETED,
    REPLIED,
    STAGE_CLOSED,
    MANUAL,
    ARCHIVED,
    CONTACT_ERASED,
    UNSUBSCRIBED,
    BOUNCED,
    COMPLAINED,
    CONSENT,
    ERROR
}
