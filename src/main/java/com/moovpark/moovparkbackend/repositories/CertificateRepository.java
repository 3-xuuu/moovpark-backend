package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CertificateRepository extends JpaRepository<Certificate, Integer> {

    List<Certificate> findByTeacherId(Integer teacherId);
}
