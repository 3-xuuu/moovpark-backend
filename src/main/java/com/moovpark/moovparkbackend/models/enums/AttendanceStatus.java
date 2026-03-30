package com.moovpark.moovparkbackend.models.enums;

public enum AttendanceStatus {
    PRESENT,          // Có mặt
    ABSENT,           // Vắng không phép
    LEAVE_REQUESTED,  // Xin nghỉ (có đơn)
    LEAVE_APPROVED,   // Đã duyệt nghỉ phép
    LATE              // Đi muộn
}
