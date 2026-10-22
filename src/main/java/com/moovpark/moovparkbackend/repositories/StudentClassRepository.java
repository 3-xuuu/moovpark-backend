package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentClass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudentClassRepository extends JpaRepository<StudentClass, StudentClass.StudentClassId> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sc FROM StudentClass sc WHERE sc.studentId = :studentId AND sc.classId = :classId")
    Optional<StudentClass> findEnrollmentForUpdate(@Param("studentId") Integer studentId, @Param("classId") Integer classId);

    List<StudentClass> findByStudentId(int studentId);

    List<StudentClass> findByClassId(int classId);

    @Query("SELECT sc.studentId FROM StudentClass sc WHERE sc.classId=:classId AND sc.status IN :statuses ORDER BY sc.studentId")
    List<Integer> findStudentIdsByClassIdAndStatusIn(@Param("classId") Integer classId,
            @Param("statuses") java.util.Collection<com.moovpark.moovparkbackend.models.enums.EnrollmentStatus> statuses);

    long countByClassIdAndStatusIn(Integer classId,
            java.util.Collection<com.moovpark.moovparkbackend.models.enums.EnrollmentStatus> statuses);

    boolean existsByStudentIdAndClassIdAndStatusIn(Integer studentId,Integer classId,
            java.util.Collection<com.moovpark.moovparkbackend.models.enums.EnrollmentStatus> statuses);

    /**
     * Variant JOIN FETCH cho ClassServiceImpl.getClass detail view.
     *
     * WHY: ClassDetail map(sc -> sc.getStudent().getFullName()) tren list StudentClass.
     *      Khong fetch → moi sc trigger 1 query LAZY load Student → N+1.
     *      Lop 30 HS = 31 query/request, fetch JOIN giam con 1.
     *
     * Khong dung DISTINCT vi (studentId, classId) unique → 1 student xuat hien dung 1 lan.
     */
    @Query("""
            SELECT sc FROM StudentClass sc
            LEFT JOIN FETCH sc.student
            WHERE sc.classId = :classId
            """)
    List<StudentClass> findByClassIdWithStudent(@Param("classId") int classId);

    @Query("SELECT COUNT(sc) FROM StudentClass sc WHERE sc.classId = :classId AND sc.isWithdrawn = false")
    int countActiveByClassId(@Param("classId") int classId);

    /**
     * Batch count active students cho nhieu class trong 1 query (GROUP BY).
     *
     * WHY: Thay the loop N lan goi countActiveByClassId() trong ClassServiceImpl.toSummary.
     *      Voi 50 classes: 50 query → 1 query.
     *
     * Return Object[]{classId, count}; service build Map<Integer, Long>.
     */
    @Query("SELECT sc.classId AS classId, COUNT(sc) AS cnt FROM StudentClass sc " +
           "WHERE sc.classId IN :classIds AND sc.isWithdrawn = false " +
           "GROUP BY sc.classId")
    List<Object[]> countActiveGroupedByClassIdIn(@Param("classIds") List<Integer> classIds);

    boolean existsByStudentIdAndClassId(int studentId, int classId);

    /** Học viên đang bảo lưu mà hạn bảo lưu đến vào hoặc trước {@code date} (kể cả đã quá hạn). */
    @Query("""
            SELECT sc FROM StudentClass sc
            WHERE sc.status = com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.FROZEN
              AND sc.frozenUntil IS NOT NULL AND sc.frozenUntil <= :date
            ORDER BY sc.frozenUntil ASC
            """)
    List<StudentClass> findFrozenUntilOnOrBefore(@Param("date") java.time.LocalDate date);

    Optional<StudentClass> findByStudentIdAndClassId(int studentId, int classId);

    @Query("""
            SELECT DISTINCT sc.studentId FROM StudentClass sc
            WHERE sc.studentId IN :studentIds
              AND sc.isWithdrawn = false
              AND (sc.classEntity.teacherId = :teacherId OR EXISTS (
                    SELECT cs.id FROM ClassSchedule cs
                    WHERE cs.classId = sc.classId AND cs.teacherId = :teacherId
              ))
            """)
    List<Integer> findActiveStudentIdsTaughtByTeacher(
            @Param("studentIds") List<Integer> studentIds,
            @Param("teacherId") Integer teacherId);

    /**
     * classId (active, chua withdrawn) ma 1 nhom hoc sinh dang theo hoc.
     *
     * <p>WHY: notification scope cho phu huynh — resolve "con minh dang hoc lop
     * nao" de loc thong bao target theo class. DISTINCT vi nhieu con co the
     * cung lop. Bo withdrawn: da rut thi khong con nhan thong bao lop do.</p>
     */
    @Query("""
            SELECT DISTINCT sc.classId FROM StudentClass sc
            WHERE sc.studentId IN :studentIds AND sc.isWithdrawn = false
            """)
    List<Integer> findActiveClassIdsByStudentIdIn(@Param("studentIds") List<Integer> studentIds);

    @Query("""
            SELECT sc FROM StudentClass sc
            WHERE sc.studentId = :studentId
              AND sc.classEntity.partnerId = :partnerId
            """)
    List<StudentClass> findByStudentIdAndPartnerId(
            @Param("studentId") int studentId,
            @Param("partnerId") int partnerId);

    @Query("""
            SELECT DISTINCT s.fullName FROM Student s JOIN StudentClass sc ON sc.studentId = s.id
            WHERE sc.classId IN (
                SELECT own.classId FROM StudentClass own JOIN own.classEntity c
                WHERE own.studentId = :studentId
                  AND (c.partnerId = :rootTenantId OR c.partner.parentId = :rootTenantId)
            )
              AND s.id <> :studentId
              AND s.fullName IS NOT NULL
            """)
    List<String> findClassmateNamesInRoot(
            @Param("studentId") Integer studentId,
            @Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT DISTINCT s.fullName FROM Student s JOIN StudentClass sc ON sc.studentId = s.id
            WHERE sc.classId IN (
                SELECT own.classId FROM StudentClass own JOIN own.classEntity c
                WHERE own.studentId = :studentId AND c.partnerId = :branchId
            )
              AND s.id <> :studentId
              AND s.fullName IS NOT NULL
            """)
    List<String> findClassmateNamesInBranch(
            @Param("studentId") Integer studentId,
            @Param("branchId") Integer branchId);
}
