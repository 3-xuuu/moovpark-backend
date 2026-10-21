package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Integer> {

    List<AssignmentSubmission> findByAssignmentId(Integer assignmentId);

    /**
     * Tổng bài nộp + số nộp trễ theo bài tập — 1 câu cho cả danh sách
     * (trước: nạp hết bài nộp của TỪNG bài tập chỉ để đếm).
     */
    @Query("SELECT s.assignmentId, COUNT(s), SUM(CASE WHEN s.isLate = true THEN 1 ELSE 0 END) "
            + "FROM AssignmentSubmission s WHERE s.assignmentId IN :ids GROUP BY s.assignmentId")
    List<Object[]> countGroupedByAssignmentIdIn(@Param("ids") java.util.Collection<Integer> ids);

    Optional<AssignmentSubmission> findByAssignmentIdAndStudentId(Integer assignmentId, Integer studentId);

    List<AssignmentSubmission> findByAssignmentIdInAndStudentId(java.util.Collection<Integer> assignmentIds, Integer studentId);

    @Query("""
            SELECT s FROM AssignmentSubmission s
            JOIN FETCH s.student
            LEFT JOIN FETCH s.parent
            WHERE s.assignmentId = :assignmentId
            ORDER BY s.submittedAt DESC
            """)
    List<AssignmentSubmission> findWithDetailsByAssignmentId(@Param("assignmentId") Integer assignmentId);

    /**
     * [APP] Lấy submissions theo list assignmentIds — dùng cho app Parent để
     * hiển thị trạng thái nộp bài của con mình.
     */
    @Query("""
            SELECT s FROM AssignmentSubmission s
            JOIN FETCH s.student
            LEFT JOIN FETCH s.parent
            WHERE s.assignmentId IN :assignmentIds
            ORDER BY s.submittedAt DESC
            """)
    List<AssignmentSubmission> findWithDetailsByAssignmentIdIn(@Param("assignmentIds") List<Integer> assignmentIds);

    /**
     * [APP - Teacher] Lấy submission theo list submissionIds — cho UI chấm bài.
     */
    @Query("""
            SELECT s FROM AssignmentSubmission s
            JOIN FETCH s.student
            LEFT JOIN FETCH s.parent
            WHERE s.id IN :ids
            ORDER BY s.submittedAt DESC
            """)
    List<AssignmentSubmission> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);
}
