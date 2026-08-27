package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.dto.response.MoovPassResponses.CheckInResult;
import com.moovpark.moovparkbackend.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface MoovPassService {
    CheckInResult checkIn(String keyCode, Integer staffId, Integer classId);

    /**
     * [APP] Lookup thong tin be/phu huynh tu QR pass — read-only.
     * <p>
     * Khong consume pass (giu nguyen firstScanAt + remainingSessions), khong ghi
     * scanLog. Dung khi staff can lien lac voi phu huynh (be lac, doi PH den don,
     * verify pass khong scan).
     *
     * @param keyCode QR payload (= MoovPassKey.keyCode)
     * @param staffId staff goi de check authorization (tenant scope)
     * @return profile day du; success=false khi key khong ton tai hoac khong thuoc
     *         tenant cua staff
     */
    MoovPassResponses.MoovPassLookupResponse lookupByKeyCode(String keyCode, Integer staffId);

    List<MoovPassResponses.ClassDto> getClassesForStaff(Integer staffId);

    MoovPassResponses.TodayHistoryResponse getTodayCheckInHistory(Integer staffId);

    /**
     * Lịch sử scan của staff trong N ngày gần nhất (bao gồm hôm nay).
     *
     * Why tái dùng `TodayHistoryResponse` shape (không tạo DTO mới):
     *   FE chỉ cần list logs + 2 count (today + total). `todayCount` giữ ý
     *   nghĩa "scan trong hôm nay" để badge dashboard tính không phải đếm lại
     *   ở client. `totalCount` vẫn là tổng lifetime của staff.
     *
     * @param staffId nhân viên cần lấy history
     * @param days    số ngày ngược về quá khứ (bao gồm hôm nay), caller đã clamp
     */
    MoovPassResponses.TodayHistoryResponse getRecentCheckInHistory(Integer staffId, int days);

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

    /**
     * [WEB ADMIN] Paginated scan history cho trang /admin/scan/history.
     *
     * @param partnerId hierarchy 1 tầng — partner + con trực tiếp
     * @param fromDate  optional, default today - 7 days
     * @param toDate    optional, default today
     * @param staffId   optional filter
     * @param passType  optional filter (1=Entry, 2=Day, 3=Session)
     */
    Page<MoovPassResponses.ScanHistoryRow> getScanHistory(
            User caller, Integer partnerId, LocalDate fromDate, LocalDate toDate,
            Integer staffId, Integer passType, Pageable pageable);
}
