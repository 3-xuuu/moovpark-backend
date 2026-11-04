package com.moovpark.moovparkbackend.models.enums;

/** Kênh của một bước MANUAL; trùng tên với {@link CrmTaskType} để tạo việc không cần bảng ánh xạ. */
public enum CrmSequenceChannel {
    CALL,
    ZALO,
    EMAIL,
    OTHER
}
