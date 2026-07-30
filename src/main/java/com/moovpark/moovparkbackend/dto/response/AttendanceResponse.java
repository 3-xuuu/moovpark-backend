package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassSchedule;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Response DTO cho Attendance nhìn từ phía phụ huynh. Entity NEVER leaks ra
 * controller (cùng quy ước với {@link LeaveRequestResponse}).
 *
 * <p>WHY DTO riêng thay vì trả entity {@code Attendance} như
 * {@code AttendanceController} (đường teacher app): entity thô không có tên lớp
 * và giờ học — phụ huynh cần thấy "Lớp Vẽ, 14:00-15:30", không phải
 * {@code classScheduleId}. Ghép thêm 2 field từ {@link ClassSchedule} ở đây,
 * KHÔNG ở AttendanceController, vì đường teacher app đã ổn định và không nên
 * đổi shape response của nó chỉ để phục vụ 1 client khác.</p>
 */
public record AttendanceResponse(
        Integer id,
        Integer classScheduleId,
        Integer studentId,
        String status,
        String note,
        LocalDate sessionDate,
        LocalTime startTime,
        LocalTime endTime,
        String className) {

    public static AttendanceResponse fromEntity(Attendance a) {
        if (a == null) return null;
        ClassSchedule schedule = a.getClassSchedule();
        return new AttendanceResponse(
                a.getId(),
                a.getClassScheduleId(),
                a.getStudentId(),
                a.getStatus() != null ? a.getStatus().name() : null,
                a.getNote(),
                // WHY ưu tiên a.getSessionDate() (denormalize, V20260730) thay vì
                //   schedule.getDate(): bản ghi tạo trước migration vẫn phải hiện được
                //   ngày đúng qua backfill, và không phụ thuộc join có load được không.
                a.getSessionDate() != null ? a.getSessionDate()
                        : (schedule != null ? schedule.getDate() : null),
                schedule != null ? schedule.getStartTime() : null,
                schedule != null ? schedule.getEndTime() : null,
                schedule != null && schedule.getClassEntity() != null
                        ? schedule.getClassEntity().getClassName() : null);
    }
}
