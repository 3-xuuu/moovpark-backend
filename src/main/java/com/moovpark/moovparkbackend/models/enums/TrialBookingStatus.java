package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một lượt học thử (V58). BOOKED, ATTENDED và CONVERTED chiếm chỗ của buổi. */
public enum TrialBookingStatus {
    BOOKED,
    ATTENDED,
    NO_SHOW,
    CANCELLED,
    /** Ở lại học: lead đã nhập học sau buổi thử này. */
    CONVERTED;

    public boolean holdsSeat() {
        return this == BOOKED || this == ATTENDED || this == CONVERTED;
    }
}
