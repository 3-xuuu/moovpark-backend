package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceBulkRequest;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.AttendanceService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@code POST /api/app/attendance/bulk} phải giữ đúng ngữ nghĩa vòng lặp cũ của app
 * (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.5): lưu tuần tự, dừng ở bản ghi lỗi đầu tiên và
 * ném đúng lỗi đó; các bản ghi trước đã lưu, các bản ghi sau không được gọi.
 */
class AttendanceBulkSubmitTest {

    private AttendanceService attendanceService;
    private TeacherRepository teacherRepository;
    private AttendanceController controller;
    private final User user = User.builder().id(7).username("t@example.test").password("x").build();

    @BeforeEach
    void setUp() {
        attendanceService = mock(AttendanceService.class);
        teacherRepository = mock(TeacherRepository.class);
        controller = new AttendanceController(attendanceService, mock(ScheduleService.class), teacherRepository,
                mock(ParentRepository.class), mock(ClassScheduleRepository.class));
        Teacher teacher = mock(Teacher.class);
        when(teacher.getId()).thenReturn(42);
        when(teacherRepository.findByUserId(7)).thenReturn(Optional.of(teacher));
    }

    @Test
    @DisplayName("Lưu mọi bản ghi theo đúng thứ tự, với teacherId của người gọi")
    void savesAllInOrder() {
        var res = controller.submitAttendanceBulk(new AttendanceBulkRequest(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null),
                new AttendanceRequest(1, 11, "ABSENT", "ốm"),
                new AttendanceRequest(1, 12, "PRESENT", null))), user);

        InOrder order = inOrder(attendanceService);
        order.verify(attendanceService).recordAttendance(1, 10, 42, "PRESENT", null);
        order.verify(attendanceService).recordAttendance(1, 11, 42, "ABSENT", "ốm");
        order.verify(attendanceService).recordAttendance(1, 12, 42, "PRESENT", null);
        assertThat(res.getBody()).isEqualTo(Map.of("success", true, "saved", 3));
    }

    @Test
    @DisplayName("Dừng ở bản ghi lỗi đầu tiên, ném đúng lỗi đó, không gọi các bản ghi sau")
    void stopsAtFirstFailure() {
        BusinessException boom = new BusinessException("Student is not enrolled in this class.");
        when(attendanceService.recordAttendance(eq(1), eq(11), anyInt(), any(), any())).thenThrow(boom);

        assertThatThrownBy(() -> controller.submitAttendanceBulk(new AttendanceBulkRequest(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null),
                new AttendanceRequest(1, 11, "PRESENT", null),
                new AttendanceRequest(1, 12, "PRESENT", null))), user)).isSameAs(boom);

        verify(attendanceService).recordAttendance(1, 10, 42, "PRESENT", null);
        verify(attendanceService, never()).recordAttendance(eq(1), eq(12), anyInt(), any(), any());
    }

    @Test
    @DisplayName("Người gọi không phải giáo viên: chặn trước khi lưu bất kỳ bản ghi nào")
    void rejectsNonTeacher() {
        when(teacherRepository.findByUserId(7)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.submitAttendanceBulk(new AttendanceBulkRequest(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null))), user)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(attendanceService);
    }
}
