package com.moovpark.moovparkbackend.models.enums;

/** Phase F2: trạng thái vé của một lượt đăng ký form sự kiện. */
public enum CrmFormTicketStatus {
    REGISTERED, WAITLISTED, CANCELLED, ATTENDED;

    /** Chiếm chỗ: đã có chỗ hoặc đã đến. */
    public boolean holdsSeat() {
        return this == REGISTERED || this == ATTENDED;
    }

    /** Còn hiệu lực (chưa huỷ): có chỗ hoặc đang chờ. */
    public boolean isActive() {
        return this != CANCELLED;
    }
}
