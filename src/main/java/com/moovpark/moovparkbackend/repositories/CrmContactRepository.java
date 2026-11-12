package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Danh sách có lọc đi qua {@link CrmContactSpecs} + {@code findAll(spec, pageable)}. */
public interface CrmContactRepository extends JpaRepository<CrmContact, Integer>, JpaSpecificationExecutor<CrmContact> {

    Optional<CrmContact> findByEmailHash(String emailHash);

    /** Duyệt toàn bộ khách theo con trỏ id (không OFFSET), dùng cho việc nền như backfill. */
    Slice<CrmContact> findByIdGreaterThanOrderByIdAsc(Integer id, Pageable pageable);

    /** Tra khách theo email đúng từng ký tự (sau chuẩn hoá) — email mã hoá nên không tìm theo chuỗi con. */
    default Optional<CrmContact> findByEmail(String email) {
        return findByEmailHash(IdentityBlindIndex.hashOf(email));
    }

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
                   c.consentAt = :at, c.consentBasis = 'Khách huỷ đăng ký', c.consentByUserId = NULL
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

    List<CrmContact> findByPhoneHash(String phoneHash);

    Optional<CrmContact> findByZaloUserId(String zaloUserId);

    Optional<CrmContact> findByWhatsAppUserId(String whatsAppUserId);

    /** Khách vừa trả lời bằng thư thật: ghi lần trả lời cuối và đẩy mốc hoạt động tới (không bao giờ lùi). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.lastRepliedAt = :at, c.updatedAt = :now,
                   c.lastActivityAt = CASE WHEN c.lastActivityAt IS NULL OR c.lastActivityAt < :at THEN :at ELSE c.lastActivityAt END
            WHERE c.id = :id
            """)
    int touchReply(@Param("id") Integer id, @Param("at") LocalDateTime at, @Param("now") LocalDateTime now);

    /** Tên tag khớp tiền tố (đã chuẩn hoá chữ thường), không trùng, theo thứ tự chữ. */
    @Query("SELECT DISTINCT t FROM CrmContact c JOIN c.tags t WHERE t LIKE :pattern ORDER BY t")
    List<String> findTagNamesStartingWith(@Param("pattern") String pattern, org.springframework.data.domain.Pageable pageable);

    @Query("SELECT c.score FROM CrmContact c WHERE c.id = :id")
    Integer scoreOf(@Param("id") Integer id);

    long countByAccountId(Integer accountId);

    /** Chỉ ghi khi điểm thật sự đổi, để tính lại điểm hàng loạt không làm mọi khách nhảy lên đầu danh sách. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.score = :score, c.updatedAt = :now WHERE c.id = :id AND c.score <> :score")
    int updateScore(@Param("id") Integer id, @Param("score") int score, @Param("now") LocalDateTime now);

    // ───────── so sánh-rồi-ghi (compare-and-set) ─────────
    // 0 dòng = giá trị hiện tại không còn là giá trị client đã thấy; service ném ConflictException (409).

    /**
     * Nâng vòng đời lên {@code to} chỉ khi đang ở một mức thấp hơn ({@code below}). Idempotent và không bao giờ hạ cấp hay
     * đè DISQUALIFIED, nên job tính điểm, nút Nhận và tạo deal gọi thoải mái. Không đổi {@code updatedAt}: nâng vòng đời
     * không được xáo thứ tự danh sách của sales.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.lifecycle = :to WHERE c.id = :id AND c.lifecycle IN :below")
    int raiseLifecycle(@Param("id") Integer id, @Param("to") CrmLifecycle to, @Param("below") java.util.Collection<CrmLifecycle> below);

    /** Như {@link #raiseLifecycle} cho cả trung tâm: deal WON làm mọi người liên hệ của trung tâm thành CUSTOMER. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.lifecycle = :to WHERE c.accountId = :accountId AND c.lifecycle IN :below")
    int raiseLifecycleByAccount(@Param("accountId") Integer accountId, @Param("to") CrmLifecycle to,
                                @Param("below") java.util.Collection<CrmLifecycle> below);

    /** Người đặt tay (MQL, DISQUALIFIED, hạ cấp): ghi thẳng, không điều kiện. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.lifecycle = :to, c.updatedAt = :now WHERE c.id = :id")
    int setLifecycle(@Param("id") Integer id, @Param("to") CrmLifecycle to, @Param("now") LocalDateTime now);

    /**
     * Bản sao của deal chính lên khách để màn cũ (phễu, bộ lọc giai đoạn, báo cáo) đọc như trước. Chỉ gọi từ
     * {@code CrmDealService}; luồng ngược (khách → deal) đi qua {@code changeStage} của khách.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.stage = :stage, c.lostReason = :lostReason, c.expectedValue = :value, c.updatedAt = :now WHERE c.id = :id")
    int mirrorDeal(@Param("id") Integer id, @Param("stage") CrmStage stage, @Param("lostReason") String lostReason,
                   @Param("value") BigDecimal value, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.stage = :to, c.lostReason = :lostReason, c.updatedAt = :now
            WHERE c.id = :id AND c.stage = :expected
            """)
    int changeStageIfCurrent(@Param("id") Integer id, @Param("expected") CrmStage expected, @Param("to") CrmStage to,
                             @Param("lostReason") String lostReason, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.ownerUserId = :owner, c.ownerAssignedAt = :assignedAt, c.assignmentStatus = :status, c.updatedAt = :now WHERE c.id = :id AND c.ownerUserId = :expected")
    int assignOwnerIfCurrent(@Param("id") Integer id, @Param("expected") Integer expected,
                             @Param("owner") Integer owner, @Param("assignedAt") LocalDateTime assignedAt,
                             @Param("status") String status, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmContact c SET c.ownerUserId = :owner, c.ownerAssignedAt = :assignedAt, c.assignmentStatus = :status, c.updatedAt = :now WHERE c.id = :id AND c.ownerUserId IS NULL")
    int assignOwnerIfUnassigned(@Param("id") Integer id, @Param("owner") Integer owner,
                                @Param("assignedAt") LocalDateTime assignedAt,
                                @Param("status") String status, @Param("now") LocalDateTime now);

    /**
     * Lead "ngâm": đã nhận, còn mở, và mốc hoạt động gần nhất (hoạt động cuối, không có thì lúc giao) cũ hơn {@code cutoff}.
     * Duyệt theo id để job xử lý từng lô.
     */
    @Query("""
            SELECT c FROM CrmContact c
            WHERE c.assignmentStatus = 'ACCEPTED' AND c.ownerUserId IS NOT NULL AND c.erasedAt IS NULL
              AND c.stage NOT IN (com.moovpark.moovparkbackend.models.enums.CrmStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.CrmStage.LOST)
              AND COALESCE(c.lastActivityAt, c.ownerAssignedAt, c.createdAt) < :cutoff
              AND c.id > :afterId
            ORDER BY c.id
            """)
    List<CrmContact> findStale(@Param("cutoff") LocalDateTime cutoff, @Param("afterId") Integer afterId,
                               org.springframework.data.domain.Pageable page);

    // ───────── SLA phản hồi (Phase C) ─────────

    /** Khách đang chạy SLA và đã quá hạn: job chuyển BREACHED. Bỏ khách đã xoá dữ liệu và deal đã đóng. */
    @Query("""
            SELECT c FROM CrmContact c
            WHERE c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING
              AND c.slaDueAt IS NOT NULL AND c.slaDueAt <= :now
              AND c.erasedAt IS NULL
              AND c.stage NOT IN (com.moovpark.moovparkbackend.models.enums.CrmStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.CrmStage.LOST)
            ORDER BY c.slaDueAt, c.id
            """)
    List<CrmContact> findSlaBreaches(@Param("now") LocalDateTime now, Pageable page);

    /** Khách đang chạy SLA và sắp tới hạn; job tự tính mốc cảnh báo theo giờ làm việc của từng nước. */
    @Query("""
            SELECT c FROM CrmContact c
            WHERE c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING
              AND c.slaDueAt IS NOT NULL AND c.slaDueAt > :now AND c.slaDueAt <= :horizon
              AND c.erasedAt IS NULL
              AND c.stage NOT IN (com.moovpark.moovparkbackend.models.enums.CrmStage.WON,
                                  com.moovpark.moovparkbackend.models.enums.CrmStage.LOST)
            ORDER BY c.slaDueAt, c.id
            """)
    List<CrmContact> findSlaWarnings(@Param("now") LocalDateTime now, @Param("horizon") LocalDateTime horizon, Pageable page);

    /**
     * Bắt đầu lần đo mới: gán người phụ trách hoặc khách vừa gửi thư/tin. Ghi bằng UPDATE có mục tiêu vì luồng thư đến
     * không sở hữu toàn bộ hồ sơ khách.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING,
                   c.slaStartedAt = :started, c.slaDueAt = :due,
                   c.firstResponseAt = NULL, c.slaBreachedAt = NULL, c.updatedAt = :now
            WHERE c.id = :id
            """)
    int startSla(@Param("id") Integer id, @Param("started") LocalDateTime started, @Param("due") LocalDateTime due,
                 @Param("now") LocalDateTime now);

    /**
     * Khách gửi thêm thư/tin khi lần đo đang chạy: KHÔNG đẩy hạn ra. Chỉ mở lần đo mới khi lần trước đã MET/BREACHED/NONE.
     * Cập nhật có điều kiện để hai webhook đến cùng lúc không cùng reset.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING,
                   c.slaStartedAt = :started, c.slaDueAt = :due,
                   c.firstResponseAt = NULL, c.slaBreachedAt = NULL, c.updatedAt = :now
            WHERE c.id = :id
              AND c.slaStatus <> com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING
            """)
    int startSlaIfNotRunning(@Param("id") Integer id, @Param("started") LocalDateTime started,
                             @Param("due") LocalDateTime due, @Param("now") LocalDateTime now);

    /** Bỏ người phụ trách: không còn nghĩa vụ phản hồi. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.NONE,
                   c.slaStartedAt = NULL, c.slaDueAt = NULL, c.firstResponseAt = NULL, c.slaBreachedAt = NULL,
                   c.updatedAt = :now
            WHERE c.id = :id
            """)
    int clearSla(@Param("id") Integer id, @Param("now") LocalDateTime now);

    /** Job đánh dấu quá hạn; điều kiện RUNNING để hai node hoặc job chạy lại không ghi đè kết quả đã xử lý. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmContact c SET c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.BREACHED,
                   c.slaBreachedAt = :breachedAt, c.updatedAt = :now
            WHERE c.id = :id AND c.slaStatus = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.RUNNING
            """)
    int markSlaBreached(@Param("id") Integer id, @Param("breachedAt") LocalDateTime breachedAt,
                        @Param("now") LocalDateTime now);

    /** Một dòng của {@link #openLoadByOwner}. */
    interface OwnerLoad {
        Integer getOwnerUserId();

        long getOpen();
    }

    /** Số khách ĐANG MỞ (chưa chốt, chưa mất) của từng người: tiêu chí "ít việc nhất" khi chia lead mới. */
    @Query("""
            SELECT c.ownerUserId AS ownerUserId, COUNT(c) AS open FROM CrmContact c
            WHERE c.ownerUserId IN :ids AND c.stage NOT IN (com.moovpark.moovparkbackend.models.enums.CrmStage.WON,
                                                            com.moovpark.moovparkbackend.models.enums.CrmStage.LOST)
            GROUP BY c.ownerUserId
            """)
    List<OwnerLoad> openLoadByOwner(@Param("ids") java.util.Collection<Integer> ids);
}
