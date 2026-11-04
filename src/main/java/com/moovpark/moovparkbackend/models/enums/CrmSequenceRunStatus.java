package com.moovpark.moovparkbackend.models.enums;

/** Trạng thái một bước đã chạy. TASK_CREATED = việc MANUAL; MESSAGE_QUEUED = thư AUTO_EMAIL đang chờ gửi. */
public enum CrmSequenceRunStatus {
    TASK_CREATED,
    MESSAGE_QUEUED,
    COMPLETED,
    SKIPPED,
    FAILED
}
