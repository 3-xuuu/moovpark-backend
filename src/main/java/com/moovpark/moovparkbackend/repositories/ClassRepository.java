package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClassRepository extends JpaRepository<ClassEntity, Integer> {

    /**
     * Khoá dòng lớp khi duyệt đơn để kiểm sĩ số — 2 đơn cùng duyệt vào chỗ cuối không cùng thấy "còn 1 chỗ".
     * Chỉ dùng ở {@code RegistrationServiceImpl.approve}; không giữ khoá lâu vì transaction duyệt rất ngắn.
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    /** Lớp theo khoá đã qua ngày kết thúc (trong {@code since}..{@code before}), chưa đóng, chưa có đợt rà soát cuối khoá (L4). */
    @Query("""
            SELECT c FROM ClassEntity c
            WHERE c.classMode = com.moovpark.moovparkbackend.models.enums.ClassMode.COHORT
              AND c.endDate IS NOT NULL AND c.endDate >= :since AND c.endDate < :before
              AND c.closedAt IS NULL AND c.cancellationStartedAt IS NULL
              AND NOT EXISTS (SELECT 1 FROM ClassEndReview r WHERE r.classId = c.id)
            """)
    List<ClassEntity> findEndedCohortWithoutReview(@Param("since") java.time.LocalDate since,
                                                   @Param("before") java.time.LocalDate before);

    /** Lớp chưa đóng của các khoá cho trước trong cây trung tâm (trung tâm mẹ + chi nhánh) — gợi ý lớp tái tục (L5). */
    @Query("""
            SELECT c FROM ClassEntity c, Partner p
            WHERE p.id = c.partnerId AND (p.id = :rootId OR p.parentId = :rootId)
              AND c.courseId IN :courseIds AND c.closedAt IS NULL AND c.cancellationStartedAt IS NULL
            ORDER BY c.startDate ASC, c.id ASC
            """)
    List<ClassEntity> findOpenByCourseIdsInTenant(@Param("rootId") Integer rootId,
                                                  @Param("courseIds") java.util.Collection<Integer> courseIds);

    @Query("SELECT c FROM ClassEntity c WHERE c.id = :id")
    Optional<ClassEntity> findByIdForUpdate(@Param("id") Integer id);

    interface BranchCountRow {
        Integer getBranchId();
        Long getCurValue();
    }

    @Query(value = """
            SELECT c.partner_id AS branchId, COUNT(*) AS curValue
            FROM classes c
            WHERE c.partner_id IN (:branchIds)
              AND c.closed_at IS NULL
            GROUP BY c.partner_id
            """, nativeQuery = true)
    List<BranchCountRow> countOpenByBranch(@Param("branchIds") List<Integer> branchIds);

    @Query("SELECT c FROM ClassEntity c WHERE c.partnerId = :partnerId OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<ClassEntity> findByPartnerId(@Param("partnerId") Integer partnerId);

    List<ClassEntity> findByPartnerIdIn(List<Integer> partnerIds);

    /**
     * Lop cua DUNG partner nay (KHONG cascade sang zone con) — khac han
     * {@link #findByPartnerId} o tren.
     *
     * WHY can ban khong cascade: dedupe ten lop khi import phai khop pham vi cua
     * {@link #existsByClassNameAndPartnerId} (luong tao le) — 2 zone khac nhau duoc phep
     * co lop trung ten. Dung ban cascade se bao trung oan giua cac zone.
     */
    List<ClassEntity> findAllByPartnerId(Integer partnerId);

    List<ClassEntity> findByTeacherId(Integer teacherId);

    @Query("""
            SELECT c FROM ClassEntity c
            WHERE c.partner.parent.id = :parentId
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByParentIdOrderByClassName(@Param("parentId") Integer parentId);

    @Query("SELECT c FROM ClassEntity c " +
            "LEFT JOIN FETCH c.studentClasses s " +
            "WHERE c.id IN :classIds")
    List<ClassEntity> findByIdInWithStudents(@Param("classIds") List<Integer> classIds);

    /** WHY: Fetch teacher in one query — avoids N+1 in class listing. */
    @Query("""
            SELECT c FROM ClassEntity c
            LEFT JOIN FETCH c.teacher
            LEFT JOIN FETCH c.partner
            WHERE c.partnerId = :partnerId
               OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByPartnerIdWithTeacher(@Param("partnerId") Integer partnerId);

    @Query("SELECT c FROM ClassEntity c WHERE c.id = :id AND (c.partnerId = :partnerId OR c.partner.parentId = :partnerId)")
    Optional<ClassEntity> findByIdAndPartnerId(@Param("id") Integer id, @Param("partnerId") Integer partnerId);

    boolean existsByClassNameAndPartnerId(String className, Integer partnerId);

    /**
     * Dem lop trong pham vi 1 tenant root (root + zone con) — quota enforcement.
     * ClassEntity khong co status -> "lop hoat dong" = tat ca lop dang ton tai.
     * Mirror scope cua findByPartnerId.
     */
    @Query("""
            SELECT COUNT(c) FROM ClassEntity c
            WHERE c.partnerId = :rootId
               OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId)
            """)
    long countByRootScope(@Param("rootId") Integer rootId);

    // ===== Pagination 2-query pattern (cf. StudentRepository) =====

    @Query("""
            SELECT c.id FROM ClassEntity c
            LEFT JOIN c.teacher t
            WHERE (c.partnerId = :partnerId
                OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(c.className) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(t.fullName)  LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageClassIds(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT c FROM ClassEntity c
            LEFT JOIN FETCH c.teacher
            LEFT JOIN FETCH c.partner
            WHERE c.id IN :ids
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByIdInWithTeacher(@Param("ids") List<Integer> ids);
}
