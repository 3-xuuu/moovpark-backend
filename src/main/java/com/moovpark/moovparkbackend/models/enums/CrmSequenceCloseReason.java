package com.moovpark.moovparkbackend.models.enums;

/** Lý do một lượt chuỗi đóng. COMPLETED = chạy hết bước; REPLIED = khách trả lời thật. */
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
    ERROR
}
