package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.LeaveRequest;

import java.util.List;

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
