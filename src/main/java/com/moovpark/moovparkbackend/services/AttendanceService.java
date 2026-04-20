package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AttendanceService {

    // ── [APP - Teacher] ──
    Attendance recordAttendance(Integer scheduleId, Integer studentId,
                                String status, String note);

    CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId);

    LeaveRequest approveLeaveRequest(Integer leaveRequestId, Integer teacherId);

    LeaveRequest rejectLeaveRequest(Integer leaveRequestId, Integer teacherId);

    List<Attendance> getBySchedule(Integer scheduleId);

    // ── [APP - Parent] ──

    /**
     * [APP] Parent gửi đơn nghỉ có kèm file ảnh minh chứng (optional).
     *
     * <p>WHY nhận {@link MultipartFile} trực tiếp ở tầng Service: tránh Controller
     * phải tự save file rồi truyền URL — sẽ rò rỉ concern storage ra layer trên.
     * Service gọi {@link FileService} nội bộ để upload.</p>
     */
    LeaveRequest submitLeaveRequest(Integer classScheduleId, Integer studentId, Integer parentId,
                                    LeaveReasonType reasonType, String customReason,
                                    MultipartFile imageFile);

    /**
     * [APP] Lấy tất cả đơn nghỉ của 1 parent (màn hình "đơn của tôi").
     */
    List<LeaveRequest> getLeaveRequestsByParent(Integer parentId);
}
