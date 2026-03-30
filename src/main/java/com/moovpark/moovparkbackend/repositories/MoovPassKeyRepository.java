package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository MoovPassKey — hỗ trợ query theo center hoặc partner.
 */
@Repository
public interface MoovPassKeyRepository extends JpaRepository<MoovPassKey, Integer> {

    Optional<MoovPassKey> findByKeyCode(String keyCode);

    // LINQ: MoovPassKeys.Where(k => k.CenterId == centerId)
    List<MoovPassKey> findByCenterId(Integer centerId);

    // LINQ: MoovPassKeys.Where(k => k.PartnerId == partnerId)
    List<MoovPassKey> findByPartnerId(Integer partnerId);

    // LINQ: MoovPassKeys count cho dashboard (center or partner)
    @Query("""
            SELECT COUNT(k) FROM MoovPassKey k
            WHERE (:isCenter = true AND k.centerId = :id)
               OR (:isCenter = false AND k.partnerId = :id)
            """)
    long countByOwner(@Param("id") Integer id, @Param("isCenter") boolean isCenter);

    // LINQ: MoovPassKeys.Include(k => k.ScanLogs).ThenInclude(sl => sl.Staff).Where(k => k.CenterId == centerId)
    @EntityGraph(attributePaths = {"scanLogs", "scanLogs.staff"})
    List<MoovPassKey> findWithScanLogsByCenterId(Integer centerId);

    @EntityGraph(attributePaths = {"scanLogs", "scanLogs.staff"})
    List<MoovPassKey> findWithScanLogsByPartnerId(Integer partnerId);

    // LINQ: MoovPassKeys.Where(k => k.StudentId == studentId || k.ParentId == parentId)
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.studentId = :studentId OR k.parentId = :parentId
            """)
    List<MoovPassKey> findByStudentIdOrParentId(
            @Param("studentId") Integer studentId,
            @Param("parentId") Integer parentId
    );
}
