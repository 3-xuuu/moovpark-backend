package com.moovpark.moovparkbackend.models.enums;

/** Việc do ai tạo; khớp CHECK {@code ck_crm_tasks_source}. */
public enum CrmTaskSource {
    MANUAL,
    /** Bước tiếp theo của một lần log nhanh. */
    QUICK_LOG,
    /** Khách trả lời thư: việc "trả lời khách" cho người phụ trách. */
    REPLY,
    SEQUENCE
}
