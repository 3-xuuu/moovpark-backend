package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.dto.response.AttendanceResponse;
import com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceService {

    // ── [APP - Teacher] ──
    /**
     * Điểm danh nhiều học viên trong MỘT transaction: một bản ghi lỗi thì không bản ghi nào được lưu
     * (TC-B-12: trước đây các dòng đứng trước dòng lỗi đã bị ghi). Trả về số bản ghi đã lưu.
     */
    int recordAttendanceBatch(Integer teacherId,
            java.util.List<com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest> records);

    /**
     * Học viên đang học của lớp mà lô điểm danh KHÔNG có dòng nào (scheduleId → studentIds). Chỉ để cảnh báo giáo viên
     * (TC-B-12): lô vẫn được lưu, không chặn. Rỗng = roster đủ.
     */
    java.util.Map<Integer, java.util.List<Integer>> missingRoster(
            java.util.List<com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest> records);

    Attendance recordAttendance(Integer scheduleId, Integer studentId, Integer teacherId,
                                String status, String note);

    CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId);

    /**
     * Giáo viên check-out buổi đã check-in. Giờ do máy chủ ghi. Gọi lại là no-op (giữ giờ check-out đầu tiên). Phải đã check-in
     * (chính mình), và buổi phải là buổi được xếp lịch cho giáo viên.
     */
    /** Check-out cuối buổi, bắt buộc ảnh; chỉ mở từ ít phút trước giờ kết thúc tới vài giờ sau. */
    CheckIn teacherCheckOut(Integer scheduleId, Integer teacherId, MultipartFile photo);

    /**
     * [APP - Teacher] Check-in kèm ảnh minh chứng + thời điểm check-in.
     *
     * <p>WHY tách khỏi {@link #teacherCheckIn(Integer, Integer)}: signature
     * khác hẳn (multipart). Ảnh bắt buộc; {@link #teacherCheckIn(Integer, Integer)} không tạo check-in mới nữa.</p>
     */
    CheckIn teacherCheckInWithPhoto(Integer scheduleId, Integer teacherId,
                                    java.time.LocalDateTime checkInTime,
                                    MultipartFile photo);

    /**
     * [APP - Teacher] Lịch sử check-in của 1 giáo viên.
     */
    List<CheckIn> getCheckInsByTeacher(Integer teacherId);

    LeaveRequestResponse.LeaveRequestDto approveLeaveRequest(Integer leaveRequestId, Integer teacherId);

    LeaveRequestResponse.LeaveRequestDto rejectLeaveRequest(Integer leaveRequestId, Integer teacherId, String reason);

    List<Attendance> getBySchedule(Integer scheduleId);

    // ── [APP - Parent] ──

    /**
     * [APP] Parent gửi đơn nghỉ có kèm file ảnh minh chứng (optional).
     *
     * <p>WHY nhận {@link MultipartFile} trực tiếp ở tầng Service: tránh Controller
     * phải tự save file rồi truyền URL — sẽ rò rỉ concern storage ra layer trên.
     * Service gọi {@link FileService} nội bộ để upload.</p>
     */
    LeaveRequestResponse.LeaveRequestDto submitLeaveRequest(Integer classScheduleId, Integer studentId, Integer parentId,
                                    LeaveReasonType reasonType, String customReason,
                                    MultipartFile imageFile);

    /**
     * [APP] Lấy tất cả đơn nghỉ của 1 parent (màn hình "đơn của tôi").
     */
    List<LeaveRequestResponse.LeaveRequestDto> getLeaveRequestsByParent(Integer parentId);

    /**
     * [APP - Teacher] Lấy attendance của nhiều buổi học cùng lúc.
     */
    List<Attendance> getByScheduleIds(List<Integer> classScheduleIds);

    /**
     * [APP - Teacher] Lấy leave request của nhiều buổi học cùng lúc.
     */
    List<LeaveRequestResponse.LeaveRequestDto> getLeaveRequestsByScheduleIds(List<Integer> classScheduleIds);

    /**
     * [APP - Parent] Lịch sử điểm danh của 1 con, để phụ huynh xem trong khoảng ngày.
     *
     * <p>WHY nhận thêm {@code requestingParentId} (khác {@code submitLeaveRequest}
     * ở trên, nơi parentId đi thẳng vào entity): đây là điểm chặn ownership — service
     * phải tự xác nhận {@code studentId} thuộc về {@code requestingParentId} trước khi
     * trả dữ liệu, KHÔNG tin controller đã lọc. Nếu không chặn ở đây, một phụ huynh
     * chỉ cần đổi {@code studentId} trên URL là xem được điểm danh con nhà khác.</p>
     *
     * @throws com.moovpark.moovparkbackend.exceptions.ForbiddenException nếu student
     *         không thuộc về parent đang gọi.
     */
    List<AttendanceResponse> getAttendanceForParent(Integer requestingParentId, Integer studentId,
                                                     LocalDate fromDate, LocalDate toDate);
}
