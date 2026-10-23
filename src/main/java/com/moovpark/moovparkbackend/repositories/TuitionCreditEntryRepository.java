package com.moovpark.moovparkbackend.repositories;
import com.moovpark.moovparkbackend.models.TuitionCreditEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface TuitionCreditEntryRepository extends JpaRepository<TuitionCreditEntry,Integer> {
    boolean existsByExitId(Integer exitId);
    List<TuitionCreditEntry> findByExitIdOrderByIdAsc(Integer exitId);
    List<TuitionCreditEntry> findByTransferIdOrderByIdAsc(Integer transferId);
    List<TuitionCreditEntry> findByAppliedTransferIdOrderByIdAsc(Integer transferId);
    List<TuitionCreditEntry> findByChargeIdOrderByIdAsc(Integer chargeId);
    List<TuitionCreditEntry> findByTopupRequestIdOrderByIdAsc(Integer topupRequestId);
    List<TuitionCreditEntry> findByRootTenantIdAndStudentIdOrderByIdAsc(Integer rootTenantId,Integer studentId);
}
