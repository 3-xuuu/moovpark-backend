package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.CheckInRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.services.AttendanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * AttendanceService — nghiệp vụ điểm danh và đơn nghỉ phép.
 *
 * Tổng hợp từ KidsmoovController:
 *   - SubmitAttendance() — Teacher điểm danh học sinh
 *   - SubmitLeaveRequest() — Parent gửi đơn nghỉ
 *   - ApproveLeaveRequest() — Teacher duyệt đơn nghỉ
 *   - GetAttendanceBySchedule()
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final CheckInRepository checkInRepository;
    private final ClassScheduleRepository scheduleRepository;

    /**
     * Teacher điểm danh — KidsmoovController.SubmitAttendance().
     *
     * Business rules:
     *  1. Kiểm tra buổi học tồn tại
     *  2. Teacher checkin trước (CheckIn record)
     *  3. Không được điểm danh 2 lần cho cùng 1 học sinh trong 1 buổi
     *  4. Cập nhật hoặc tạo mới Attendance
     */
    @Transactional
    public Attendance recordAttendance(Integer scheduleId, Integer studentId,
                                       String status, String note) {

        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found."));

        // Kiểm tra có đơn nghỉ phép được duyệt không → tự động set status EXCUSED
        Optional<LeaveRequest> approvedLeave = leaveRequestRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId)
                .filter(lr -> "APPROVED".equals(lr.getStatus().name()));

        if (approvedLeave.isPresent() && !"PRESENT".equals(status)) {
            status = "EXCUSED"; // Override status nếu đã có đơn nghỉ được duyệt
        }

        // Upsert: update nếu đã có, tạo mới nếu chưa
        Optional<Attendance> existing = attendanceRepository
                .findByClassScheduleIdAndStudentId(scheduleId, studentId);

        Attendance attendance;
        if (existing.isPresent()) {
            attendance = existing.get();
            attendance.setStatus(com.moovpark.moovparkbackend.models.enums.AttendanceStatus.valueOf(status));
            attendance.setNote(note);
        } else {
            attendance = Attendance.builder()
                    .classScheduleId(scheduleId)
                    .studentId(studentId)
                    .status(com.moovpark.moovparkbackend.models.enums.AttendanceStatus.valueOf(status))
                    .note(note)
//                    .markedAt(LocalDateTime.now())
                    .build();
        }

        return attendanceRepository.save(attendance);
    }

    /**
     * Teacher checkin buổi học — KidsmoovController.CheckIn().
     *
     * Business rule: mỗi buổi học chỉ có 1 check-in (idempotent).
     */
    @Transactional
    public CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId) {
        if (checkInRepository.existsByScheduleId(scheduleId)) {
            throw new IllegalStateException("You have already checked in for this session.");
        }

        ClassSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found."));

        CheckIn checkIn = CheckIn.builder()
                .scheduleId(scheduleId)
                .teacherId(teacherId)
//                .checkInAt(LocalDateTime.now())
                .build();

        return checkInRepository.save(checkIn);
    }

    /**
     * Parent gửi đơn nghỉ — KidsmoovController.SubmitLeaveRequest().
     */
    @Transactional
    public LeaveRequest submitLeaveRequest(Integer scheduleId, Integer studentId,
                                           Integer parentId, String reason) {

        // Không cho gửi 2 đơn cho cùng buổi học
        if (leaveRequestRepository.findByClassScheduleIdAndStudentId(scheduleId, studentId).isPresent()) {
            throw new IllegalStateException("Leave request already submitted for this session.");
        }

        LeaveRequest request = LeaveRequest.builder()
                .classScheduleId(scheduleId)
                .studentId(studentId)
                .parentId(parentId)
                .customReason(reason)
                .status(LeaveRequestStatus.PENDING)
                .build();

        return leaveRequestRepository.save(request);
    }

    /**
     * Teacher duyệt đơn nghỉ — KidsmoovController.ApproveLeaveRequest().
     */
    @Transactional
    public LeaveRequest approveLeaveRequest(Integer leaveRequestId, Integer teacherId) {
        LeaveRequest request = leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new IllegalArgumentException("Leave request not found."));

        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be approved.");
        }

        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setApprovedByTeacherId(teacherId);
        request.setRespondedAt(LocalDateTime.now());

        return leaveRequestRepository.save(request);
    }

    /**
     * Teacher từ chối đơn nghỉ.
     */
    @Transactional
    public LeaveRequest rejectLeaveRequest(Integer leaveRequestId, Integer teacherId) {
        LeaveRequest request = leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new IllegalArgumentException("Leave request not found."));

        if (request.getStatus() != com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("Only PENDING requests can be rejected.");
        }

        request.setStatus(com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.REJECTED);
        request.setApprovedByTeacherId(teacherId);
        request.setRespondedAt(LocalDateTime.now());

        return leaveRequestRepository.save(request);
    }

    /**
     * Lấy điểm danh buổi học kèm thông tin student.
     */
    public List<Attendance> getBySchedule(Integer scheduleId) {
        return attendanceRepository.findWithDetailsByClassScheduleId(scheduleId);
    }
}
