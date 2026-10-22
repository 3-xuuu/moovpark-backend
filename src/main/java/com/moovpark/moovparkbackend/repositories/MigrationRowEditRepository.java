package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationRowEdit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MigrationRowEditRepository extends JpaRepository<MigrationRowEdit, Long> {

    List<MigrationRowEdit> findByJobId(Long jobId);

    Optional<MigrationRowEdit> findByJobIdAndSheetAndRowNo(Long jobId, String sheet, int rowNo);
}
