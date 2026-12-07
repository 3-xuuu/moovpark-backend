package com.moovpark.moovparkbackend.models.enums;

/** Vì sao học viên có quyền học bù ({@code makeup_rights.source}, V53). */
public enum MakeupRightSource {
    /** Nghỉ có phép, báo trước đủ hạn. */
    EXCUSED_ABSENCE,
    /** Trung tâm huỷ buổi học. */
    CENTER_CANCELLED,
    /** Học vụ cấp tay cho trường hợp đơn nghỉ gửi sát buổi / ngoại lệ. */
    MANUAL
}
