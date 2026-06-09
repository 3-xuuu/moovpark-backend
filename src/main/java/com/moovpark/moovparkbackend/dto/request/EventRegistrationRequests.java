package com.moovpark.moovparkbackend.dto.request;

public class EventRegistrationRequests {

    /**
     * Admin: Approve registration → CONFIRMED, tăng Event.currentBookings.
     * Invoice fields tuỳ chọn — chỉ lưu khi invoiceRequested=true (event có giá).
     */
    public record ApproveRegistrationRequest(
            Boolean invoiceRequested,
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail
    ) {}
}
