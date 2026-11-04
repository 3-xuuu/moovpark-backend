package com.moovpark.moovparkbackend.models.enums;

/** Trạng thái một bước đã chạy. 7a chỉ dùng TASK_CREATED rồi COMPLETED. */
public enum CrmSequenceRunStatus {
    TASK_CREATED,
    COMPLETED,
    SKIPPED,
    FAILED
}
