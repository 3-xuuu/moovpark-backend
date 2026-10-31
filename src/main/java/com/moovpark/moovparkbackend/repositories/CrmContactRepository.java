package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/** Danh sách có lọc đi qua {@link CrmContactSpecs} + {@code findAll(spec, pageable)}. */
public interface CrmContactRepository extends JpaRepository<CrmContact, Integer>, JpaSpecificationExecutor<CrmContact> {

    Optional<CrmContact> findByEmailHash(String emailHash);

    /** Tra khách theo email đúng từng ký tự (sau chuẩn hoá) — email mã hoá nên không tìm theo chuỗi con. */
    default Optional<CrmContact> findByEmail(String email) {
        return findByEmailHash(IdentityBlindIndex.hashOf(email));
    }

    Optional<CrmContact> findBySourceAndSourceRefId(CrmSource source, Integer sourceRefId);

    // ───────── UPDATE có mục tiêu ─────────
    // Mỗi hàm chỉ ghi đúng cột của mình, kèm điều kiện chặn lùi. Dùng cho luồng không sở hữu hồ sơ khách (webhook,
    // thư đến, tính điểm, link huỷ đăng ký): lưu cả entity sẽ ghi đè những gì sales vừa sửa. `updatedAt` được đặt
    // tay vì UPDATE JPQL không chạy @PreUpdate.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.bouncedAt = :at, c.updatedAt = :at WHERE c.id = :id AND c.bouncedAt IS NULL")
    int markBounced(@Param("id") Integer id, @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.complainedAt = :at, c.updatedAt = :at WHERE c.id = :id AND c.complainedAt IS NULL")
    int markComplained(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Idempotent: bấm lại link huỷ không đổi mốc đã ghi. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.unsubscribedAt = :at, c.updatedAt = :at,
                   c.marketingConsent = com.moovpark.moovparkbackend.models.enums.CrmConsent.WITHDRAWN,
                   c.consentAt = :at, c.consentBasis = 'Khách huỷ đăng ký'
            WHERE c.id = :id AND c.unsubscribedAt IS NULL
            """)
    int markUnsubscribed(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Mốc hoạt động chỉ đi tới: ghi bù một việc cũ không kéo "lần liên hệ cuối" lùi lại. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.lastActivityAt = :at, c.updatedAt = :now
            WHERE c.id = :id AND (c.lastActivityAt IS NULL OR c.lastActivityAt < :at)
            """)
    int touchActivity(@Param("id") Integer id, @Param("at") LocalDateTime at, @Param("now") LocalDateTime now);

    /** Chỉ ghi khi điểm thật sự đổi, để tính lại điểm hàng loạt không làm mọi khách nhảy lên đầu danh sách. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.score = :score, c.updatedAt = :now WHERE c.id = :id AND c.score <> :score")
    int updateScore(@Param("id") Integer id, @Param("score") int score, @Param("now") LocalDateTime now);

    // ───────── so sánh-rồi-ghi (compare-and-set) ─────────
    // 0 dòng = giá trị hiện tại không còn là giá trị client đã thấy; service ném ConflictException (409).

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.stage = :to, c.lostReason = :lostReason, c.updatedAt = :now
            WHERE c.id = :id AND c.stage = :expected
            """)
    int changeStageIfCurrent(@Param("id") Integer id, @Param("expected") CrmStage expected, @Param("to") CrmStage to,
                             @Param("lostReason") String lostReason, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.ownerUserId = :owner, c.updatedAt = :now WHERE c.id = :id AND c.ownerUserId = :expected")
    int assignOwnerIfCurrent(@Param("id") Integer id, @Param("expected") Integer expected,
                             @Param("owner") Integer owner, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.ownerUserId = :owner, c.updatedAt = :now WHERE c.id = :id AND c.ownerUserId IS NULL")
    int assignOwnerIfUnassigned(@Param("id") Integer id, @Param("owner") Integer owner, @Param("now") LocalDateTime now);
}
