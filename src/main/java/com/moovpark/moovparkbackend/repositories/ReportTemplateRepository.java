package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, Integer> {

    List<ReportTemplate> findByPartnerId(Integer partnerId);

    List<ReportTemplate> findByCourseId(Integer courseId);

    List<ReportTemplate> findByPartnerIdAndCourseId(Integer partnerId, Integer courseId);

    Optional<ReportTemplate> findByIdAndPartnerId(Integer id, Integer partnerId);
}
