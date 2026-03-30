package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportRepository extends JpaRepository<Report, Integer> {

    List<Report> findByStudentId(Integer studentId);

    List<Report> findByTeacherId(Integer teacherId);

    List<Report> findByClassId(Integer classId);

    List<Report> findByPartnerId(Integer partnerId);

    List<Report> findByStudentIdAndPartnerId(Integer studentId, Integer partnerId);
}
