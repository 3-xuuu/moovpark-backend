package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PortalDocumentVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PortalDocumentVersionRepository extends JpaRepository<PortalDocumentVersion, Long> {
    List<PortalDocumentVersion> findByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(Integer investmentId, String documentType);

    Optional<PortalDocumentVersion> findTopByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(Integer investmentId, String documentType);
}
