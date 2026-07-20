package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PortalDocumentComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PortalDocumentCommentRepository extends JpaRepository<PortalDocumentComment, Long> {
    List<PortalDocumentComment> findByInvestmentIdAndDocumentTypeOrderByCreatedAtAsc(Integer investmentId, String documentType);
}
