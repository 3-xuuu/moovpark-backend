package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PeriodReport;
import com.moovpark.moovparkbackend.models.enums.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Mọi truy vấn mặc định bỏ phiếu đã xoá mềm ({@code deleted_at IS NULL}). */
@Repository
public interface PeriodReportRepository extends JpaRepository<PeriodReport, Integer> {

    @Query("SELECT r FROM PeriodReport r WHERE r.id = :id AND r.deletedAt IS NULL")
    Optional<PeriodReport> findLiveById(@Param("id") Integer id);

    /** Khoá dòng khi chuyển trạng thái: hai người cùng duyệt một phiếu không cùng thấy bước cũ. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PeriodReport r WHERE r.id = :id AND r.deletedAt IS NULL")
    Optional<PeriodReport> findLiveByIdForUpdate(@Param("id") Integer id);

    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.studentId = :studentId AND r.classId = :classId AND r.periodId = :periodId
              AND r.deletedAt IS NULL
            """)
    Optional<PeriodReport> findLiveByStudentClassPeriod(@Param("studentId") Integer studentId,
                                                        @Param("classId") Integer classId,
                                                        @Param("periodId") Integer periodId);

    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.periodId = :periodId AND r.deletedAt IS NULL
              AND (:classId IS NULL OR r.classId = :classId)
            ORDER BY r.classId, r.studentId
            """)
    List<PeriodReport> findLiveByPeriod(@Param("periodId") Integer periodId, @Param("classId") Integer classId);

    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.teacherId = :teacherId AND r.rootTenantId = :rootTenantId AND r.deletedAt IS NULL
            ORDER BY r.createdAt DESC
            """)
    List<PeriodReport> findLiveByTeacher(@Param("teacherId") Integer teacherId,
                                         @Param("rootTenantId") Integer rootTenantId);

    /** Kể cả phiếu đã xoá mềm: bản chụp của nó có thể còn tham chiếu mẫu. */
    @Query("SELECT COUNT(r) > 0 FROM PeriodReport r WHERE r.reportTemplateId = :templateId")
    boolean existsByTemplateId(@Param("templateId") Integer templateId);

    @Query("SELECT COUNT(r) > 0 FROM PeriodReport r WHERE r.periodId = :periodId AND r.deletedAt IS NULL")
    boolean existsLiveByPeriodId(@Param("periodId") Integer periodId);

    @Query("""
            SELECT COUNT(r) > 0 FROM PeriodReport r
            WHERE r.periodId = :periodId AND r.classId = :classId AND r.deletedAt IS NULL
            """)
    boolean existsLiveByPeriodIdAndClassId(@Param("periodId") Integer periodId, @Param("classId") Integer classId);

    /** Phiếu của kỳ chưa tới trạng thái cuối và chưa từng đánh dấu "không phát hành" — chặn khoá kỳ. */
    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.periodId = :periodId AND r.deletedAt IS NULL AND r.notReleased = FALSE
              AND r.status <> com.moovpark.moovparkbackend.models.enums.ReportStatus.APPROVED
            """)
    List<PeriodReport> findUnfinishedByPeriod(@Param("periodId") Integer periodId);

    /** Phiếu đã duyệt nhưng chưa công bố (MANUAL_BULK) của kỳ. */
    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.periodId = :periodId AND r.deletedAt IS NULL AND r.notReleased = FALSE
              AND r.status = com.moovpark.moovparkbackend.models.enums.ReportStatus.APPROVED
              AND r.releasedAt IS NULL
            """)
    List<PeriodReport> findApprovedUnreleasedByPeriod(@Param("periodId") Integer periodId);

    /**
     * Phiếu phụ huynh đọc được của các con: đã có bản phát hành, tới ngày công bố, không bị đánh dấu không phát hành.
     * Chưa nạp nội dung — nội dung lấy từ bản chụp.
     */
    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.studentId IN :studentIds AND r.rootTenantId = :rootTenantId
              AND r.deletedAt IS NULL AND r.notReleased = FALSE
              AND r.publishedRevisionNo IS NOT NULL AND r.releasedAt IS NOT NULL AND r.releasedAt <= :now
            ORDER BY r.releasedAt DESC
            """)
    List<PeriodReport> findReleasedForStudents(@Param("studentIds") Collection<Integer> studentIds,
                                               @Param("rootTenantId") Integer rootTenantId,
                                               @Param("now") LocalDateTime now);

    /** Phiếu đã phát hành của một lớp trong một kỳ — nguồn trung bình lớp và xếp hạng (luật 11). */
    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.classId = :classId AND r.periodId = :periodId
              AND r.deletedAt IS NULL AND r.notReleased = FALSE
              AND r.publishedRevisionNo IS NOT NULL AND r.releasedAt IS NOT NULL AND r.releasedAt <= :now
            """)
    List<PeriodReport> findReleasedByClassAndPeriod(@Param("classId") Integer classId,
                                                    @Param("periodId") Integer periodId,
                                                    @Param("now") LocalDateTime now);

    /** Cùng điều kiện trên cho học viên có kỳ kết thúc trước {@code before} — nguồn "kỳ trước" (luật 7). */
    @Query("""
            SELECT r FROM PeriodReport r
            WHERE r.studentId = :studentId AND r.rootTenantId = :rootTenantId
              AND r.deletedAt IS NULL AND r.notReleased = FALSE AND r.publishedRevisionNo IS NOT NULL
            """)
    List<PeriodReport> findPublishedForStudent(@Param("studentId") Integer studentId,
                                               @Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT r.status, COUNT(r) FROM PeriodReport r
            WHERE r.periodId = :periodId AND r.deletedAt IS NULL
            GROUP BY r.status
            """)
    List<Object[]> countByStatus(@Param("periodId") Integer periodId);
}
