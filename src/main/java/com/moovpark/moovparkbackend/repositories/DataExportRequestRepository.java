package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.DataExportRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DataExportRequestRepository extends JpaRepository<DataExportRequest, Integer> {
    List<DataExportRequest> findByStudentIdAndRequestedByParentIdOrderByCreatedAtDesc(Integer studentId, Integer parentId);
}
