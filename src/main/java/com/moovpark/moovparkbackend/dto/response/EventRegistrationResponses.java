package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.time.LocalDateTime;

/**
 * DTO responses cho luong Event Registration & Check-in.
 *
 * WHY tach class container (record bundled)?
 *   → Cung domain (event ticket), khong xung dang 1 file/DTO. Pattern giong
 *     {@link GuestOrderResponses}, {@link MoovPassKeyResponses}.
 */
public final class EventRegistrationResponses {

    private EventRegistrationResponses() {}

    /**
     * Public view — khach mo link tu email, render trang ticket co QR.
     * WHY khong leak field internal (rejectionReason, partnerId, checkedInCount)?
     *   → Public context, chi can du de in/xuat trinh tai cua.
     */
    @Builder
    public record PublicTicketView(
            String ticketCode,
            String qrCodeData,            // base64 PNG
            String customerName,
            Integer numberOfPeople,
            String status,                // CONFIRMED / CANCELLED — neu CANCELLED hien thi "void"
            // Event info (snapshot — neu admin edit sau khi gui email, khach van see correct version qua re-fetch)
            Integer eventId,
            String eventTitle,
            String eventLocation,
            LocalDateTime eventStartDate,
            LocalDateTime eventEndDate,
            String eventCoverImage,
            // Partner info — phong khi event do zone con to chuc, hien thi sieu thi/center
            String partnerName,
            String partnerAddress,
            String partnerHotline
    ) {}

    /**
     * Reception scan response — staff quet ma, nhan ve thong tin de quyet dinh cho vao.
     */
    @Builder
    public record CheckInResult(
            boolean success,
            String message,
            String ticketCode,
            String customerName,
            String customerPhone,
            String eventTitle,
            Integer numberOfPeople,
            Integer alreadyCheckedIn,     // truoc lan quet nay
            Integer checkedInNow,         // lan quet nay them bao nhieu
            Integer remaining,            // sau lan quet nay con bao nhieu chua vao
            LocalDateTime checkedInAt
    ) {}

    /**
     * Admin check-in dashboard — 1 row per registration trong 1 event.
     */
    @Builder
    public record CheckInRow(
            Integer registrationId,
            String customerName,
            String customerPhone,
            Integer numberOfPeople,
            Integer checkedInCount,
            String status,
            LocalDateTime checkedInAt,
            String ticketCode
    ) {}

    /**
     * [WEB ADMIN] 1 row scan-history tab event — flatten registration + event
     * info để FE render bảng trực tiếp.
     */
    public record EventScanHistoryRow(
            Integer registrationId,
            String ticketCode,
            String customerName,
            String customerPhone,
            Integer numberOfPeople,
            Integer checkedInCount,
            LocalDateTime checkedInAt,
            Integer eventId,
            String eventTitle,
            Integer partnerId
    ) {}

    /**
     * Tom tat live cho admin: stats event hom nay.
     */
    @Builder
    public record CheckInDashboard(
            Integer eventId,
            String eventTitle,
            LocalDateTime eventStartDate,
            LocalDateTime eventEndDate,
            boolean expired,
            int totalConfirmed,           // tong nguoi da approve
            int totalCheckedIn,           // tong nguoi da quet
            int totalRegistrations,       // tong record CONFIRMED
            int totalArrived,             // so registration co checkedInAt
            java.util.List<CheckInRow> rows
    ) {}
}
