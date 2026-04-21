package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademicProgramRepository extends JpaRepository<AcademicProgram, Integer> {
    List<AcademicProgram> findByPartnerId(Integer partnerId);
    List<AcademicProgram> findByPartnerIdIn(List<Integer> partnerIds);
    Optional<AcademicProgram> findByIdAndPartnerId(Integer id, Integer partnerId);
}
