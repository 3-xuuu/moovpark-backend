package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AffiliateDocumentRepository extends JpaRepository<AffiliateDocument, Long> {

    List<AffiliateDocument> findAllByAffiliateIdOrderByUploadedAtDesc(Long affiliateId);

    List<AffiliateDocument> findAllByAffiliateIdInOrderByUploadedAtDesc(List<Long> affiliateIds);

    boolean existsByAffiliateIdAndVerifiedAtIsNotNull(Long affiliateId);
}
