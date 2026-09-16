package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ExternalReference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExternalReferenceRepository extends JpaRepository<ExternalReference, Long> {

    Optional<ExternalReference> findByRootPartnerIdAndSourceSystemAndEntityTypeAndExternalId(
            Integer rootPartnerId, String sourceSystem, String entityType, String externalId);

    List<ExternalReference> findByRootPartnerIdAndSourceSystemAndEntityType(
            Integer rootPartnerId, String sourceSystem, String entityType);

    @Modifying
    @Query("DELETE FROM ExternalReference e WHERE e.jobId = :jobId AND e.targetType = :targetType AND e.targetId = :targetId")
    int deleteByJobAndTarget(@Param("jobId") Long jobId,
                             @Param("targetType") String targetType,
                             @Param("targetId") Integer targetId);
}
