package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.BatchResult;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.SnapshotDetail;
import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface ChurnRiskWorkflowService {

    BatchResult runAll(LocalDate asOf);

    BatchResult runRoot(Integer rootTenantId, LocalDate asOf);

    Page<SnapshotDetail> list(Integer rootTenantId, Integer branchId,
                              ChurnRiskHandlingStatus status, Pageable pageable);

    SnapshotDetail get(Integer id, Integer rootTenantId, Integer branchId);

    SnapshotDetail updateStatus(Integer id, String status, String note,
                                Integer rootTenantId, Integer branchId, Integer actingUserId);
}
