package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MoovPassKeyRepository extends JpaRepository<MoovPassKey, Integer> {

    Optional<MoovPassKey> findByKeyCode(String keyCode);

    List<MoovPassKey> findByPartnerId(Integer partnerId);

    // WHY: Quy về PartnerId duy nhất cho tất cả các loại trung tâm/đối tác.
    long countByPartnerId(Integer partnerId);

    @EntityGraph(attributePaths = {"scanLogs", "scanLogs.staff"})
    List<MoovPassKey> findWithScanLogsByPartnerId(Integer partnerId);

    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.studentId = :studentId OR k.parentId = :parentId
            """)
    List<MoovPassKey> findByStudentIdOrParentId(
            @Param("studentId") Integer studentId,
            @Param("parentId") Integer parentId
    );

    boolean existsByKeyCode(String keyCode);

    /**
     * WHY: Center-aware query — center sees all keys under its children too.
     * Used when Partner.type == CENTER.
     */
    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "scanLogs", "scanLogs.staff"})
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.partnerId IN :partnerIds
            ORDER BY k.generatedAt DESC
            """)
    List<MoovPassKey> findWithDetailsByPartnerIds(@Param("partnerIds") List<Integer> partnerIds);

    /** WHY: Single partner — normal partner sees only own keys. */
    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "scanLogs", "scanLogs.staff"})
    @Query("""
            SELECT k FROM MoovPassKey k
            WHERE k.partnerId = :partnerId
            ORDER BY k.generatedAt DESC
            """)
    List<MoovPassKey> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    @EntityGraph(attributePaths = {"student", "parent", "classEntity", "partner"})
    List<MoovPassKey> findByIdIn(List<Integer> ids);
}
