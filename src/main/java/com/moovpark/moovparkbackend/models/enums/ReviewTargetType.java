package com.moovpark.moovparkbackend.models.enums;

/**
 * Doi tuong duoc phu huynh danh gia (rating 1-5 + nhan xet).
 *
 * <p>WHY polymorphic (1 bang reviews, target_type + target_id) thay vi 3 bang
 * rieng: cung shape (rating/comment/parent/student), khac moi target_id. Gop
 * giup aggregate + list dung chung query, them target moi (CENTER...) khong doi
 * schema.</p>
 */
public enum ReviewTargetType {
    /** target_id = class_schedule.id (1 buoi hoc cu the). */
    SESSION,
    /** target_id = classes.id (ca lop/khoa). */
    CLASS,
    /** target_id = teachers.id. */
    TEACHER
}
