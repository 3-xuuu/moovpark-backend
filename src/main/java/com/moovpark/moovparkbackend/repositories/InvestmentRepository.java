package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Investment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvestmentRepository extends JpaRepository<Investment, Integer> {

    /** Đã ký tay trên Portal mà chưa có bản PDF cho lần ký hoặc lần đối ứng mới nhất. */
    @org.springframework.data.jpa.repository.Query("select i from Investment i, InvestmentDocumentAcceptance a "
            + "where a.investmentId = i.id and upper(a.documentCode) = 'CONTRACT' and a.signatureImage is not null "
            + "and a.acceptedAt is not null and i.contractTerms is not null and i.docusignCompletedAt is null "
            + "and not exists (select 1 from SignedDocument d "
            + "where d.kind = com.moovpark.moovparkbackend.models.ContractKind.INVESTOR_CONTRACT "
            + "and d.subjectId = i.id and d.createdAt >= coalesce(i.countersignedAt, a.acceptedAt))")
    java.util.List<Investment> findDrawnWithoutCopy();

    /** Đã ký xong trên DocuSign mà chưa tải được bản PDF về. */
    @org.springframework.data.jpa.repository.Query("select i from Investment i where i.docusignCompletedAt is not null "
            + "and i.docusignEnvelopeId is not null "
            + "and not exists (select 1 from SignedDocument d where d.envelopeId = i.docusignEnvelopeId)")
    java.util.List<Investment> findSignedWithoutCopy();

    // Email da MA HOA (random IV) -> khong so sanh thang cot duoc. Giu NGUYEN ten
    // method cu (default method tu hash) de call site khong doi; dual-path
    // "hash = :h OR cot = :plain" cho row cu chua backfill (xem UserRepository).
    @org.springframework.data.jpa.repository.Query("SELECT i FROM Investment i WHERE (i.emailHash = :hash OR i.email = :plain)")
    Optional<Investment> findByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(i) > 0 FROM Investment i WHERE (i.emailHash = :hash OR i.email = :plain)")
    boolean existsByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    default Optional<Investment> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    default boolean existsByEmail(String email) {
        return email != null && existsByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    Optional<Investment> findByDocusignEnvelopeId(String envelopeId);

    /** Hồ sơ khác có đang dùng tệp này không, xét cả ảnh mặt bằng và xác nhận số dư. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT COUNT(i) > 0 FROM Investment i
            WHERE i.id <> :id
              AND (LOCATE(:url, i.premisesImages) > 0 OR LOCATE(:url, i.bankConfirmationFiles) > 0)
            """)
    boolean isProfileFileUsedByAnother(@org.springframework.data.repository.query.Param("id") Integer id,
                                       @org.springframework.data.repository.query.Param("url") String url);

    /** Đếm deal ĐANG LÀM (SUBMITTED/VERIFIED) của 1 sales — dùng cho auto-gán (chọn
     *  người ít deal mở nhất). DRAFT bỏ hoang và REJECTED không phải việc đang làm,
     *  không tính vào tải — xem PORTAL_FLOW_HARDENING_PLAN.md mục P6. */
    long countByAssignedSalesIdAndStatusIn(Long assignedSalesId, java.util.Collection<String> statuses);
}
