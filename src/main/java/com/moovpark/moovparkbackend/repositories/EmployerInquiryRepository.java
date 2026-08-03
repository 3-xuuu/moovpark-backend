package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.EmployerInquiry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmployerInquiryRepository extends JpaRepository<EmployerInquiry, Integer> {

    List<EmployerInquiry> findAllByOrderByCreatedAtDesc();
}
