package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Integer> {

    List<LeaveRequest> findByStudentId(Integer studentId);

    /**
     * Đếm đơn nghỉ theo học sinh cho CẢ danh sách — 1 query.
     *
     * <p>WHY: {@code getStudentRegistrationStats} cũ gọi {@code findByStudentId}
     * trong vòng lặp rồi chỉ lấy {@code .size()} — tức là kéo toàn bộ entity về
     * chỉ để đếm, mỗi học sinh 1 round-trip.</p>
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT lr.studentId AS studentId, COUNT(lr) AS total
            FROM LeaveRequest lr
            WHERE lr.studentId IN :studentIds
            GROUP BY lr.studentId
            """)
    List<StudentCount> countByStudentIdIn(
            @org.springframework.data.repository.query.Param("studentIds") List<Integer> studentIds);

    @org.springframework.data.jpa.repository.Query("""
            SELECT lr FROM LeaveRequest lr JOIN lr.classSchedule cs
            WHERE lr.studentId IN :studentIds
              AND cs.partnerId IN :partnerIds
              AND cs.date BETWEEN :from AND :to
              AND lr.status <> com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.REJECTED
            """)
    List<LeaveRequest> findChurnRiskEvidence(
            @org.springframework.data.repository.query.Param("studentIds") List<Integer> studentIds,
            @org.springframework.data.repository.query.Param("partnerIds") List<Integer> partnerIds,
            @org.springframework.data.repository.query.Param("from") LocalDate from,
            @org.springframework.data.repository.query.Param("to") LocalDate to);

    /** Projection dùng chung cho các aggregate "đếm theo học sinh". */
    interface StudentCount {
        Integer getStudentId();
        long getTotal();
    }

    /**
     * Đơn nghỉ còn ảnh đính kèm của buổi học trước {@code before} trong cây một trung tâm gốc — nguồn cho
     * {@code LeaveAttachmentRetentionJob} (A13-04). Đơn đã dọn có attachmentUrl null nên không bị quét lại.
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT lr FROM LeaveRequest lr JOIN lr.classSchedule cs
            WHERE lr.attachmentUrl IS NOT NULL
              AND (cs.partnerId = :rootId
                   OR cs.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
              AND cs.date < :before
            """)
    List<LeaveRequest> findExpiredAttachmentsInRootScope(
            @org.springframework.data.repository.query.Param("rootId") Integer rootId,
            @org.springframework.data.repository.query.Param("before") LocalDate before);

    /** Đơn đang chờ duyệt của buổi chưa kết thúc trở đi trong cây một trung tâm — hàng đợi của học vụ/lễ tân (A4-03). */
    @org.springframework.data.jpa.repository.Query("""
            SELECT lr FROM LeaveRequest lr
            JOIN FETCH lr.classSchedule cs
            JOIN FETCH lr.student
            WHERE lr.status = com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus.PENDING
              AND (cs.partnerId = :rootId
                   OR cs.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            ORDER BY cs.date, lr.id
            """)
    List<LeaveRequest> findPendingInRootScope(
            @org.springframework.data.repository.query.Param("rootId") Integer rootId);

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
