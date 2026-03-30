package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AttendanceService {
    Attendance recordAttendance(Integer scheduleId, Integer studentId,
                                       String status, String note);
    CheckIn teacherCheckIn(Integer scheduleId, Integer teacherId);
    LeaveRequest submitLeaveRequest(Integer scheduleId, Integer studentId,
                                           Integer parentId, String reason);
    LeaveRequest approveLeaveRequest(Integer leaveRequestId, Integer teacherId);
    LeaveRequest rejectLeaveRequest(Integer leaveRequestId, Integer teacherId);
    List<Attendance> getBySchedule(Integer scheduleId);

}
