package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportAcknowledgement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ReportAcknowledgementRepository extends JpaRepository<ReportAcknowledgement, Integer> {

    boolean existsByReportIdAndRevisionNoAndParentId(Integer reportId, Integer revisionNo, Integer parentId);

    List<ReportAcknowledgement> findByParentIdAndReportIdIn(Integer parentId, Collection<Integer> reportIds);

    List<ReportAcknowledgement> findByReportIdIn(Collection<Integer> reportIds);
}
