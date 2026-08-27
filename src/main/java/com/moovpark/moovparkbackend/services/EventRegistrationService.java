package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.PublicTicketView;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EventRegistrationService {

    /**
     * Public — visitor submit registration tu landing page.
     *
     * WHY tach method rieng:
     *   1) Force status=PENDING bat ke client gui gi → security.
     *   2) Validate phone format, cap so nguoi ≤ 10 → chong abuse.
     *   3) KHONG check capacity hard tai submit → admin co the override
     *      (vd phu huynh la VIP). Capacity check soft: warn nhung van accept.
     */
    EventRegistration submitRegistration(EventRegistration registration);

    /** @deprecated Use {@link #pagePartnerRegistrations}. */
    @Deprecated
    List<EventRegistration> getPartnerRegistrations(User caller, Integer partnerId, String status);

    /** Paginated + searchable. status="" = all, search="" = no filter. */
    Page<EventRegistration> pagePartnerRegistrations(
            User caller, Integer partnerId, String status, String search, Pageable pageable);

    /** Admin — list cho 1 event cu the. */
    List<EventRegistration> getEventRegistrations(User caller, Integer eventId);

    /**
     * Admin approve → status=CONFIRMED, tang Event.currentBookings += numberOfPeople.
     *
     * WHY @Transactional o impl?
     *   → Atomic: update status + increment counter trong cung 1 transaction.
     *     Tranh truong hop status update success nhung counter fail → drift.
     */
    EventRegistration approveRegistration(
            User caller, Integer registrationId, ApproveRegistrationRequest request);

    /** Admin reject voi ly do. KHONG thay doi Event.currentBookings. */
    EventRegistration rejectRegistration(User caller, Integer registrationId, String reason);

    /**
     * Admin cancel registration da CONFIRMED → giam counter.
     *
     * WHY tach khoi reject? → Reject = visitor khong xung dang. Cancel = visitor
     *   da approved nhung huy (vd visitor goi xin khong tham gia).
     */
    EventRegistration cancelRegistration(User caller, Integer registrationId);

    void deleteRegistration(User caller, Integer registrationId);

    /**
     * Resend email ve voi link xem QR. Yeu cau registration da CONFIRMED + co email.
     *
     * WHY: Khach mat email goc, bao admin gui lai. KHONG sinh ma moi —
     *      ticketCode da gan lien voi registration, gui lai cung 1 link.
     */
    void resendTicketEmail(User caller, Integer registrationId);

    /**
     * [PUBLIC] Tra ve thong tin ve + QR theo ticketCode. Dung cho khach mo link tu email.
     *
     * WHY public (khong auth)?
     *   → ticketCode 12-15 ky tu (EVT-{eventId}-{5digits}) du entropy de chong brute-force.
     *     Neu sau nay can tighter security → them view_token field hoac signed URL.
     */
    PublicTicketView getPublicTicket(String ticketCode);
}
