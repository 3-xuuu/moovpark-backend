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
 * {@code POST /api/app/attendance/bulk}: controller chỉ kiểm tra người gọi là giáo viên rồi giao cả lô cho
 * {@link AttendanceService#recordAttendanceBatch} (MỘT transaction — lỗi ở dòng nào thì không dòng nào được lưu, TC-B-12).
 * Tính atomic được kiểm bằng {@code AcademicStabilityIT#bulkAttendanceIsAtomic}.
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
    @DisplayName("Giao cả lô, đúng thứ tự, với teacherId của người gọi; trả về số bản ghi đã lưu")
    void delegatesTheWholeBatch() {
        var records = List.of(
                new AttendanceRequest(1, 10, "PRESENT", null),
                new AttendanceRequest(1, 11, "ABSENT", "ốm"),
                new AttendanceRequest(1, 12, "PRESENT", null));
        when(attendanceService.recordAttendanceBatch(42, records)).thenReturn(3);

        var res = controller.submitAttendanceBulk(new AttendanceBulkRequest(records), user);

        verify(attendanceService).recordAttendanceBatch(42, records);
        verify(attendanceService, never()).recordAttendance(any(), any(), any(), any(), any());
        assertThat(res.getBody()).isEqualTo(Map.of("success", true, "saved", 3));
    }

    @Test
    @DisplayName("Lỗi của lô được ném nguyên vẹn ra ngoài")
    void propagatesTheBatchFailure() {
        BusinessException boom = new BusinessException("Student is not enrolled in this class.");
        when(attendanceService.recordAttendanceBatch(eq(42), any())).thenThrow(boom);

        assertThatThrownBy(() -> controller.submitAttendanceBulk(new AttendanceBulkRequest(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null),
                new AttendanceRequest(1, 11, "PRESENT", null))), user)).isSameAs(boom);
    }

    @Test
    @DisplayName("Người gọi không phải giáo viên: chặn trước khi lưu bất kỳ bản ghi nào")
    void rejectsNonTeacher() {
        when(teacherRepository.findByUserId(7)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.submitAttendanceBulk(new AttendanceBulkRequest(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null))), user)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(attendanceService);
    }

    @Test
    @DisplayName("Roster thiếu học viên: vẫn lưu nhưng trả warnings ROSTER_INCOMPLETE kèm danh sách thiếu (TC-B-12)")
    void warnsWhenTheRosterIsIncomplete() {
        var records = List.of(new AttendanceRequest(1, 10, "PRESENT", null));
        when(attendanceService.recordAttendanceBatch(42, records)).thenReturn(1);
        when(attendanceService.missingRoster(records)).thenReturn(Map.of(1, List.of(11, 12)));

        var res = controller.submitAttendanceBulk(new AttendanceBulkRequest(records), user);

        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) res.getBody();
        assertThat(body).containsEntry("saved", 1);
        assertThat(body.get("warnings")).isEqualTo(List.of(
                Map.of("code", "ROSTER_INCOMPLETE", "scheduleId", 1, "missingStudentIds", List.of(11, 12))));
    }
}
