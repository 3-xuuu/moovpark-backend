package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointVoidRequest;
import com.moovpark.moovparkbackend.models.enums.PointVoidRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PointVoidRequestRepository extends JpaRepository<PointVoidRequest, Integer> {

    boolean existsByOrderIdAndStatus(Integer orderId, PointVoidRequestStatus status);

    List<PointVoidRequest> findTop200ByRootPartnerIdOrderByCreatedAtDescIdDesc(Integer rootPartnerId);

    List<PointVoidRequest> findTop200ByRootPartnerIdAndStatusOrderByCreatedAtDescIdDesc(
            Integer rootPartnerId, PointVoidRequestStatus status);

    List<PointVoidRequest> findTop200ByRootPartnerIdAndSellerNodeIdOrderByCreatedAtDescIdDesc(
            Integer rootPartnerId, Integer sellerNodeId);

    List<PointVoidRequest> findTop200ByRootPartnerIdAndSellerNodeIdAndStatusOrderByCreatedAtDescIdDesc(
            Integer rootPartnerId, Integer sellerNodeId, PointVoidRequestStatus status);

    List<PointVoidRequest> findTop50ByRequestedByUserIdOrderByCreatedAtDescIdDesc(Integer userId);

    /** Khoá dòng trước khi quyết định: hai người duyệt cùng lúc thì người sau thấy yêu cầu đã được xử lý. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PointVoidRequest r WHERE r.id = :id")
    Optional<PointVoidRequest> findByIdForUpdate(@Param("id") Integer id);
}
