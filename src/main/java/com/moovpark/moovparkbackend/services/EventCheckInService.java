package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInDashboard;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInResult;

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
    CheckInResult scan(String ticketCode, Integer count, Integer staffId);

    /**
     * Admin dashboard live: thong tin event + danh sach registration CONFIRMED.
     * Filter o repository level → khong load PENDING/REJECTED ra de nhe payload.
     */
    CheckInDashboard getEventDashboard(Integer eventId);
}
