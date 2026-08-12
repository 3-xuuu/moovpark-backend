package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.BranchPayrollProposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface BranchPayrollProposalRepository extends JpaRepository<BranchPayrollProposal, Integer> {
    List<BranchPayrollProposal> findByBranchIdOrderByCreatedAtDesc(Integer branchId);
    List<BranchPayrollProposal> findByRootPartnerIdAndStatusOrderByCreatedAtAsc(Integer rootPartnerId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM BranchPayrollProposal p WHERE p.id = :id")
    Optional<BranchPayrollProposal> findForReview(@Param("id") Integer id);
}
