package com.moovpark.moovparkbackend.repositories;
import com.moovpark.moovparkbackend.models.EnrollmentTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface EnrollmentTransferRepository extends JpaRepository<EnrollmentTransfer,Integer> {
    Optional<EnrollmentTransfer> findByRootTenantIdAndQuoteHash(Integer rootTenantId,String quoteHash);
}
