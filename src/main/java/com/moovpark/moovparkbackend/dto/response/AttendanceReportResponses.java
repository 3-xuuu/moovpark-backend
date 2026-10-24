package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * DTO cho nhóm báo cáo điểm danh ({@code /api/statistics/partner/attendance/**}).
 *
 * <h3>Khái niệm dùng xuyên suốt</h3>
 * <ul>
 *   <li><b>session</b> — một buổi học ({@code class_schedules}). Buổi CANCELLED bị
 *       loại khỏi mọi phép tính.</li>
 *   <li><b>slot</b> — một cặp (buổi học × học sinh đang theo học lớp đó). Đây mới là
 *       đơn vị đúng để tính tỉ lệ chuyên cần: một buổi 20 học sinh sinh ra 20 slot.</li>
 *   <li><b>notRecorded</b> — slot KHÔNG có bản ghi điểm danh nào. WHY phải tách khỏi
 *       {@code absent}: mô hình cũ không phân biệt "giáo viên chưa điểm danh" với
 *       "học sinh có mặt", nên mọi tỉ lệ đều bị thổi phồng.</li>
 * </ul>
 */
public class AttendanceReportResponses {

        /**
         * Số liệu tổng quan cho một khoảng ngày.
         *
         * @param totalSessions      tổng số buổi (đã loại CANCELLED)
         * @param sessionsRecorded   số buổi có ÍT NHẤT 1 bản ghi điểm danh
         * @param sessionRecordRate  {@code sessionsRecorded / totalSessions * 100}
         * @param teacherCheckInRate tỉ lệ buổi mà giáo viên đã check-in
         * @param totalSlots         tổng slot (buổi × học sinh theo học)
         * @param attendanceRate     {@code (present + late) / totalSlots * 100} —
         *                           đi muộn vẫn tính là đã đến lớp
         */
        public record AttendanceSummary(
                        LocalDate fromDate,
                        LocalDate toDate,
                        long totalSessions,
                        long sessionsRecorded,
                        double sessionRecordRate,
                        long sessionsTeacherCheckedIn,
                        double teacherCheckInRate,
                        long totalSlots,
                        long present,
                        long absent,
                        long late,
                        long leaveApproved,
                        long leaveRequested,
                        long notRecorded,
                        double attendanceRate) {
        }

        /**
         * Một dòng "theo học sinh".
         *
         * @param currentAbsentStreak số buổi vắng LIÊN TIẾP tính từ buổi gần nhất trở
         *                            về trước. Đây là tín hiệu bỏ học sớm — quan trọng
         *                            hơn tổng số buổi vắng rải rác.
         */
        public record StudentAttendanceRow(
                        Integer studentId,
                        String studentName,
                        String className,
                        long totalSlots,
                        long present,
                        long absent,
                        long late,
                        long onLeave,
                        long notRecorded,
                        double attendanceRate,
                        int currentAbsentStreak) {
        }

        /** Trang kết quả "theo học sinh". Sắp xếp tỉ lệ chuyên cần TĂNG dần (tệ nhất lên đầu). */
        public record StudentAttendancePage(
                        List<StudentAttendanceRow> content,
                        int page,
                        int size,
                        long totalElements,
                        int totalPages) {
        }

        /** Một dòng "theo lớp". */
        public record ClassAttendanceRow(
                        Integer classId,
                        String className,
                        Integer partnerId,
                        String partnerName,
                        long totalSessions,
                        long totalSlots,
                        long present,
                        long absent,
                        long late,
                        long notRecorded,
                        double attendanceRate) {
        }

        /**
         * Một dòng "theo giáo viên".
         *
         * @param sessionsFullyRecorded số buổi mà MỌI học sinh theo học đều đã có bản ghi
         *                              điểm danh. Khác {@code sessionsRecorded}: điểm danh
         *                              nửa lớp rồi thoát vẫn tính là "có điểm danh" nhưng
         *                              KHÔNG tính là "điểm danh đủ".
         * @param avgMinutesLate        số phút check-in muộn trung bình, đã kẹp sàn 0
         */
        public record TeacherAttendanceRow(
                        Integer teacherId,
                        String teacherName,
                        long scheduledSessions,
                        long checkedInSessions,
                        double checkInRate,
                        double avgMinutesLate,
                        long sessionsFullyRecorded,
                        double fullRecordRate) {
        }

        /** Một điểm trên biểu đồ theo ngày. */
        public record DailyTrendPoint(
                        LocalDate date,
                        long totalSessions,
                        long totalSlots,
                        long present,
                        long absent,
                        long late,
                        long notRecorded,
                        double attendanceRate) {
        }

        /** Wrapper cho các list response không phân trang. */
        public record ClassAttendanceResult(List<ClassAttendanceRow> classes, long total) {
        }

        /**
         * Một lần check-in của giáo viên: để trung tâm xem ảnh và giờ thật.
         *
         * @param minutesLate số phút sau giờ bắt đầu, kẹp sàn 0
         */
        public record TeacherCheckInDetail(
                        Integer id,
                        Integer scheduleId,
                        Integer teacherId,
                        String teacherName,
                        Integer classId,
                        String className,
                        java.time.LocalDate sessionDate,
                        java.time.LocalTime startTime,
                        java.time.LocalDateTime checkInTime,
                        long minutesLate,
                        java.time.LocalDateTime checkOutTime,
                        /** Phút từ check-in tới check-out; null nếu chưa check-out. */
                        Long minutesWorked,
                        String photoUrl,
                        String checkOutPhotoUrl) {
        }

        public record TeacherAttendanceResult(List<TeacherAttendanceRow> teachers, long total) {
        }

        public record DailyTrendResult(List<DailyTrendPoint> points, long total) {
        }
}
