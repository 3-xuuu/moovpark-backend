package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một quyền học bù ({@code makeup_rights.status}, V53). */
public enum MakeupRightStatus {
    /** Còn quyền, chưa đặt buổi. */
    AVAILABLE,
    /** Đã đặt vào một buổi của lớp khác, chờ đến học. */
    BOOKED,
    /** Đã đi học bù (điểm danh có mặt / đi muộn). */
    USED,
    /** Quá hạn, hoặc đã đặt nhưng không đến. */
    EXPIRED,
    /** Học viên rời lớp gốc nên quyền không còn nghĩa. */
    CANCELLED
}
