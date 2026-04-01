package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository cho ClassEntity (tên đổi từ Class để tránh clash java.lang.Class).
 */
@Repository
public interface ClassRepository extends JpaRepository<ClassEntity, Integer> {

    // LINQ: Classes.Where(c => c.PartnerId == partnerId)
    List<ClassEntity> findByPartnerId(Integer partnerId);

    List<ClassEntity> findByPartnerIdIn(List<Integer> partnerIds);

    // LINQ: Classes.Where(c => c.Partner.CenterId == centerId)

    List<ClassEntity> findByPartner_Center_Id(Integer centerId);
    // LINQ: Classes.Where(c => c.TeacherId == teacherId)

    List<ClassEntity> findByTeacherId(Integer teacherId);
    // LINQ: Classes.Where(c => c.Partner.CenterId == centerId).OrderBy(c => c.ClassName)

    @Query("""
            SELECT c FROM ClassEntity c
            WHERE c.partner.center.id = :centerId
            ORDER BY c.className ASC
            """)
    List<ClassEntity> findByCenterIdOrderByClassName(@Param("centerId") Integer centerId);


    @Query("SELECT DISTINCT c FROM ClassEntity c " +
            "LEFT JOIN FETCH c.studentClasses sc " +
            "WHERE c.id IN :classIds")
    List<ClassEntity> findByIdInWithStudentClasses(@Param("classIds") List<Integer> classIds);
}
