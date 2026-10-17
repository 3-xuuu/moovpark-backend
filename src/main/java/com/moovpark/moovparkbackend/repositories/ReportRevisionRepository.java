package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReportRevisionRepository extends JpaRepository<ReportRevision, Integer> {

    List<ReportRevision> findByReportIdOrderByRevisionNoDesc(Integer reportId);

    /** Có bản chụp nào dùng mẫu này không (nội dung revision là JSON, nên tra theo khoá {@code reportTemplateId}). */
    @Query(value = "SELECT EXISTS (SELECT 1 FROM report_revisions WHERE (CAST(content AS jsonb) ->> 'reportTemplateId') = CAST(:templateId AS text))",
            nativeQuery = true)
    boolean existsByTemplateId(@Param("templateId") Integer templateId);

    Optional<ReportRevision> findByReportIdAndRevisionNo(Integer reportId, Integer revisionNo);

    Optional<ReportRevision> findByVerificationCode(String verificationCode);

    /**
     * Bản chụp đã phát hành của cả lô phiếu trong 1 câu (không N+1): ghép {@code report_id} với
     * {@code published_revision_no} của phiếu.
     */
    @Query("""
            SELECT rev FROM ReportRevision rev, PeriodReport r
            WHERE r.id IN :reportIds AND rev.reportId = r.id AND rev.revisionNo = r.publishedRevisionNo
            """)
    List<ReportRevision> findPublishedSnapshots(@Param("reportIds") Collection<Integer> reportIds);
}
