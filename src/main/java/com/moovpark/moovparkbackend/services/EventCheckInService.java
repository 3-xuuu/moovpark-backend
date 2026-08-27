package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInDashboard;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInResult;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.EventScanHistoryRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.moovpark.moovparkbackend.models.User;

import java.time.LocalDate;

/**
 * EventCheckInService — Quan ly luong check-in tai cua su kien.
 *
 * WHY tach service rieng (khong nhet vao EventRegistrationService)?
 *   → SRP: registration lifecycle (submit/approve/reject/cancel) khac han voi
 *     check-in lifecycle (scan QR, validate event window, tang count). Mix lai →
 *     service phinh to, kho test, vi pham SRP.
 *   → Tuong lai add audit log (EventCheckInLog) hoac multi-checkpoint check-in (vd
 *     vao cong + vao khu workshop) thi gom vao day, khong dung den registration service.
 */
public interface EventCheckInService {

    /**
     * Staff quet QR → validate & tang checkedInCount.
     *
     * @param ticketCode ma QR (vd "EVT-12-A4F3K")
     * @param count      so nguoi cho vao lan nay (default = remaining neu null)
     * @param staffId    id staff dang scan (audit, hien tai chua persist log)
     */
    CheckInResult scan(String ticketCode, Integer count, User caller);

    /**
     * Admin dashboard live: thong tin event + danh sach registration CONFIRMED.
     * Filter o repository level → khong load PENDING/REJECTED ra de nhe payload.
     */
    CheckInDashboard getEventDashboard(Integer eventId, User caller);

    /**
     * [WEB ADMIN] Paginated history các registration đã check-in của partner
     * (+ con 1 tầng) trong khoảng thời gian.
     *
     * @param partnerId scope (cha sees tự + con trực tiếp)
     * @param fromDate  optional, default = today - 7d
     * @param toDate    optional, default = today
     */
    Page<EventScanHistoryRow> getCheckInHistory(
            Integer partnerId, LocalDate fromDate, LocalDate toDate, Pageable pageable, User caller);
}
