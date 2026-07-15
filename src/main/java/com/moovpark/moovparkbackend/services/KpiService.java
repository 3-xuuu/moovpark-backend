package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetSlaRequest;
import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSeries;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.SlaSetting;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.StaffDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.SeriesBucket;

/**
 * KPI roll-up. Số liệu rút ra từ {@code leads} + {@code lead_activities} +
 * {@code messages}; không lưu gì ngoài chỉ tiêu và ngưỡng SLA. Theo tháng
 * (yyyy-MM; mặc định tháng hiện tại).
 */
public interface KpiService {

    /** KPI của người đăng nhập (staff: của mình; chủ trường: cả phòng). */
    KpiSummary myKpi(User user, String period);

    /**
     * Bảng xếp hạng một nhóm role — chỉ chủ sở hữu.
     *
     * @param branchId chỉ chủ trung tâm dùng: thu hẹp về một chi nhánh con.
     * @param role     StaffRole cần xếp hạng; null → SALES (giữ hành vi cũ).
     */
    Leaderboard leaderboard(User user, String period, Integer branchId, String role);

    /**
     * Chuỗi doanh thu cho biểu đồ, cùng phạm vi với {@link #myKpi} (staff: của mình;
     * chủ sở hữu: cả node + chi nhánh con). {@code bucket} = độ chia trục thời gian
     * (ngày/tuần/tháng/quý/năm); {@code count} = số điểm gần nhất, null → mặc định của
     * bucket. Client cũ vẫn gọi được với bucket=MONTH.
     */
    KpiSeries series(User user, SeriesBucket bucket, Integer count);

    /** Chủ trường đặt/cập nhật chỉ tiêu. */
    void setTarget(User user, SetTargetRequest request);

    /**
     * Chi tiết một staff: KPI + lead đang phụ trách + việc gần đây. Chỉ chủ sở hữu.
     * Bảng xếp hạng nói ai đứng cuối; màn này nói vì sao.
     */
    StaffDetail staffDetail(User user, Integer staffId, String period);

    /** Ngưỡng phản hồi (SLA) đang áp dụng cho tenant của caller. */
    SlaSetting getSla(User user);

    /** Chủ trường đặt ngưỡng phản hồi. Ghi vào node ROOT — SLA là lời hứa của cả trường. */
    SlaSetting setSla(User user, SetSlaRequest request);

    /**
     * Báo cáo tháng của cả trường, dạng PDF. Chỉ chủ sở hữu.
     *
     * <p>Gói lại đúng những gì màn hình đã hiển thị (KPI tổng, xếp hạng tư vấn viên,
     * chỉ tiêu, doanh thu 6 tháng) để mang vào cuộc họp. Không có chỉ số nào chỉ tồn
     * tại trong bản PDF — thứ không đáng hiện trên dashboard cũng không đáng in.</p>
     */
    byte[] monthlyReportPdf(User user, String period, String lang);
}
