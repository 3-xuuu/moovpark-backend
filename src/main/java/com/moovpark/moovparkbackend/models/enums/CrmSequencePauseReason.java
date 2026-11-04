package com.moovpark.moovparkbackend.models.enums;

/**
 * Lý do tạm dừng. AUTO_REPLY tự mở lại sau số ngày làm việc cấu hình; MANUAL chờ người bấm.
 * TEMPLATE_ARCHIVED/MISSING_VARIABLES/NO_EMAIL là lỗi dữ liệu của bước AUTO_EMAIL: runner dừng tạo thư cho tới khi người
 * dùng sửa dữ liệu rồi bấm mở lại.
 */
public enum CrmSequencePauseReason {
    MANUAL,
    AUTO_REPLY,
    TEMPLATE_ARCHIVED,
    MISSING_VARIABLES,
    NO_EMAIL
}
