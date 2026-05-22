package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Integer> {

    List<LeaveRequest> findByStudentId(Integer studentId);

    List<LeaveRequest> findByClassScheduleId(Integer classScheduleId);

    List<LeaveRequest> findByStudentIdAndStatus(Integer studentId, LeaveRequestStatus status);

    Optional<LeaveRequest> findByClassScheduleIdAndStudentId(Integer classScheduleId, Integer studentId);

    // Load kèm classSchedule và student để tránh N+1 khi teacher duyệt đơn
    @EntityGraph(attributePaths = {"student", "classSchedule", "parent"})
    List<LeaveRequest> findWithDetailsByClassScheduleIdIn(List<Integer> classScheduleIds);

    @EntityGraph(attributePaths = {"student", "classSchedule", "parent"})
    Optional<LeaveRequest> findWithDetailsById(Integer id);

    /**
     * [APP] Danh sách đơn nghỉ của 1 parent (dùng màn hình "đơn của tôi" trong app).
     * WHY @EntityGraph: tránh N+1 khi render màn list cần tên student, ngày học,
     *      tên GV duyệt đơn.
     */
    @EntityGraph(attributePaths = {"student", "classSchedule", "approvedByTeacher"})
    List<LeaveRequest> findByParentIdOrderByIdDesc(Integer parentId);
}
