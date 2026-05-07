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

    List<StudentClass> findByStudentId(int studentId);

    List<StudentClass> findByClassId(int classId);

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

    Optional<StudentClass> findByStudentIdAndClassId(int studentId, int classId);

    @Query("""
            SELECT sc FROM StudentClass sc
            WHERE sc.studentId = :studentId
              AND sc.classEntity.partnerId = :partnerId
            """)
    List<StudentClass> findByStudentIdAndPartnerId(
            @Param("studentId") int studentId,
            @Param("partnerId") int partnerId);
}
