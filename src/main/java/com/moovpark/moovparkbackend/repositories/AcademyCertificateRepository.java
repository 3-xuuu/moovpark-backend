package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyCertificate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademyCertificateRepository extends JpaRepository<AcademyCertificate, Integer> {

    Optional<AcademyCertificate> findByEnrollmentId(Integer enrollmentId);

    List<AcademyCertificate> findByUserIdOrderByIssuedAtDesc(Integer userId);

    Optional<AcademyCertificate> findByCertificateNo(String certificateNo);
}
