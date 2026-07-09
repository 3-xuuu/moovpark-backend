package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSeries;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.models.User;

/**
 * Sales KPI roll-up. Numbers derive from leads + lead_stage_events; nothing is
 * stored except targets. Month-scoped (yyyy-MM; default = current month).
 */
public interface KpiService {

    /** KPI của người đăng nhập (SALES: của mình; chủ trường: cả phòng). */
    KpiSummary myKpi(User user, String period);

    /**
     * Bảng xếp hạng SALES — chỉ chủ sở hữu.
     * @param branchId chỉ chủ trung tâm dùng: thu hẹp về một chi nhánh con.
     */
    Leaderboard leaderboard(User user, String period, Integer branchId);

    /**
     * Chuỗi KPI {@code months} tháng gần nhất cho biểu đồ, cùng phạm vi với
     * {@link #myKpi} (SALES: của mình; chủ sở hữu: cả node + chi nhánh con).
     */
    KpiSeries series(User user, int months);

    /** Chủ trường đặt/cập nhật chỉ tiêu. */
    void setTarget(User user, SetTargetRequest request);
}
