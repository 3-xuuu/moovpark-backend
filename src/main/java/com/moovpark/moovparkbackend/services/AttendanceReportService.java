package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AttendanceReportResponses.*;
import com.moovpark.moovparkbackend.models.User;

import java.time.LocalDate;

/**
 * Báo cáo điểm danh cấp trung tâm / chi nhánh.
 *
 * <p>Mọi method nhận {@code User} thay vì {@code partnerId}: phạm vi dữ liệu được
 * resolve từ chính JWT qua {@link CallerContextService#templateScope}, KHÔNG tin tham số client
 * truyền vào. Cùng nguyên tắc với {@code ReportController} và
 * {@code StatisticsController} — sửa ở backend là mọi client đúng theo.</p>
 */
public interface AttendanceReportService {

    AttendanceSummary summary(User user, LocalDate fromDate, LocalDate toDate, Integer classId);

    StudentAttendancePage byStudent(User user, LocalDate fromDate, LocalDate toDate,
                                   Integer classId, int page, int size);

    ClassAttendanceResult byClass(User user, LocalDate fromDate, LocalDate toDate);

    TeacherAttendanceResult byTeacher(User user, LocalDate fromDate, LocalDate toDate);

    /** Từng lần check-in của giáo viên trong khoảng ngày (tối đa 500, mới nhất trước). */
    java.util.List<TeacherCheckInDetail> teacherCheckIns(User user, LocalDate fromDate, LocalDate toDate);

    DailyTrendResult dailyTrend(User user, LocalDate fromDate, LocalDate toDate, Integer classId);

    /** Excel nhiều sheet: Tổng quan / Theo học sinh / Theo lớp / Theo giáo viên. */
    byte[] exportExcel(User user, LocalDate fromDate, LocalDate toDate, Integer classId);

    /** PDF một trang: tổng quan + danh sách học sinh cần chú ý. */
    byte[] exportPdf(User user, LocalDate fromDate, LocalDate toDate, Integer classId, String lang);
}
