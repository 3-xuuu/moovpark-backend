package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DataDeletionRequestRepository extends JpaRepository<DataDeletionRequest, Integer> {

    /** CENTER xem hàng đợi của tenant mình, lọc theo trạng thái nếu có. */
    Page<DataDeletionRequest> findByRootTenantIdAndStatusOrderByCreatedAtDesc(
            Integer rootTenantId, DataDeletionRequestStatus status, Pageable pageable);

    Page<DataDeletionRequest> findByRootTenantIdOrderByCreatedAtDesc(Integer rootTenantId, Pageable pageable);

    /** Parent xem lịch sử yêu cầu mình đã gửi. */
    List<DataDeletionRequest> findByRequestedByParentIdOrderByCreatedAtDesc(Integer parentId);

    /** Chặn gửi trùng: 1 học sinh không có 2 request PENDING cùng lúc. */
    boolean existsByStudentIdAndStatus(Integer studentId, DataDeletionRequestStatus status);
}
