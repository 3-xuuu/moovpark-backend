package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Integer> {

    List<RegistrationRequest> findByStudentId(Integer studentId);

    List<RegistrationRequest> findByClassId(Integer classId);

    List<RegistrationRequest> findByPartnerId(Integer partnerId);

    List<RegistrationRequest> findByStudentIdAndStatus(Integer studentId, RegistrationStatus status);

    boolean existsByStudentIdAndClassId(Integer studentId, Integer classId);

    // Load kèm các relations khi xử lý payment
    @EntityGraph(attributePaths = {"student", "classEntity", "parent", "partner"})
    List<RegistrationRequest> findWithDetailsByPartnerId(Integer partnerId);
}
