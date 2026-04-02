package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ClassRepository extends JpaRepository<ClassEntity, Integer> {

    List<ClassEntity> findByPartnerId(Integer partnerId);

    List<ClassEntity> findByPartnerIdIn(List<Integer> partnerIds);

    List<ClassEntity> findByTeacherId(Integer teacherId);

    @Query("""
            SELECT c FROM ClassEntity c
            WHERE c.partner.parent.id = :parentId
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByParentIdOrderByClassName(@Param("parentId") Integer parentId);

    @Query("SELECT DISTINCT c FROM ClassEntity c " +
            "LEFT JOIN FETCH c.students s " +
            "WHERE c.id IN :classIds")
    List<ClassEntity> findByIdInWithStudents(@Param("classIds") List<Integer> classIds);
}
