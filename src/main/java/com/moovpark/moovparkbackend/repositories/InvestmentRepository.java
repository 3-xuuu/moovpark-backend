package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Investment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvestmentRepository extends JpaRepository<Investment, Integer> {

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
