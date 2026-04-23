package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClassRepository extends JpaRepository<ClassEntity, Integer> {

    @Query("SELECT c FROM ClassEntity c WHERE c.partnerId = :partnerId OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<ClassEntity> findByPartnerId(@Param("partnerId") Integer partnerId);

    List<ClassEntity> findByPartnerIdIn(List<Integer> partnerIds);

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
            WHERE c.partnerId = :partnerId
               OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByPartnerIdWithTeacher(@Param("partnerId") Integer partnerId);

    Optional<ClassEntity> findByIdAndPartnerId(Integer id, Integer partnerId);

    boolean existsByClassNameAndPartnerId(String className, Integer partnerId);
}
