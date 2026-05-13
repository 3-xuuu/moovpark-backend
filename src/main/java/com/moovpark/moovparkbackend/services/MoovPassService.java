package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.dto.response.MoovPassResponses.CheckInResult;

import java.time.LocalDate;
import java.util.List;

public interface MoovPassService {
    CheckInResult checkIn(String keyCode, Integer staffId, Integer classId);


    List<MoovPassResponses.ClassDto> getClassesForStaff(Integer staffId);

    MoovPassResponses.TodayHistoryResponse getTodayCheckInHistory(Integer staffId);

    /**
     * [APP] Dashboard cho mobile MoovPass app (Staff/Gate Scanner).
     *
     * @param partnerId partner thực hiện check-in (bắt buộc)
     * @param fromDate  start date (optional — default = today - 30d)
     * @param toDate    end date (optional — default = today)
     * @param staffId   filter theo staff (optional — null = tất cả staff)
     */
    MoovPassResponses.ScanDashboardResponse getScanDashboard(
            Integer partnerId, LocalDate fromDate, LocalDate toDate, Integer staffId);
}
