package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RegistrationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Integer> {

    @Query("SELECT r FROM RegistrationRequest r WHERE r.partnerId = :partnerId OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<RegistrationRequest> findByPartnerId(@Param("partnerId") Integer partnerId);

    List<RegistrationRequest> findByStudentId(Integer studentId);

    boolean existsByStudentIdAndClassId(Integer studentId, Integer classId);

    @Query("SELECT r FROM RegistrationRequest r " +
           "JOIN FETCH r.student s " +
           "JOIN FETCH r.classEntity c " +
           "LEFT JOIN FETCH r.parent p " +
           "WHERE r.partnerId = :partnerId " +
           "   OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId) " +
           "ORDER BY r.createdAt DESC")
    List<RegistrationRequest> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);
}
