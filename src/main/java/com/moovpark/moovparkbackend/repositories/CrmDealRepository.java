package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CrmDealRepository extends JpaRepository<CrmDeal, Integer>, JpaSpecificationExecutor<CrmDeal> {

    boolean existsByAccountIdAndStage(Integer accountId, com.moovpark.moovparkbackend.models.enums.CrmStage stage);

    List<CrmDeal> findByAccountIdOrderByCreatedAtDesc(Integer accountId);

    /** Deal của khách với tư cách người liên hệ chính, trừ các giai đoạn bị loại. Service chọn "deal chính" trong danh sách này. */
    List<CrmDeal> findByPrimaryContactIdAndStageNotIn(Integer contactId, java.util.Collection<CrmStage> excluded);

    Optional<CrmDeal> findFirstByPrimaryContactIdOrderByCreatedAtDesc(Integer contactId);

    boolean existsByPrimaryContactId(Integer contactId);

    /** Trong danh sách khách: những ai đã là người liên hệ chính của một deal nào đó (một câu cho cả trang backfill). */
    @Query("SELECT DISTINCT d.primaryContactId FROM CrmDeal d WHERE d.primaryContactId IN :ids")
    List<Integer> findPrimaryContactIdsIn(@Param("ids") java.util.Collection<Integer> ids);

    /**
     * So sánh-rồi-ghi giai đoạn: 0 dòng = deal không còn ở giai đoạn client đã thấy (người khác vừa kéo thẻ). Ghi luôn mốc
     * vào giai đoạn mới và mốc đóng để ràng buộc {@code ck_crm_deals_closed} luôn đúng. {@code updatedAt} đặt tay vì
     * UPDATE JPQL không chạy {@code @PreUpdate}.
     *
     * <p>WHY KHÔNG {@code clearAutomatically}: đường khách → deal ({@code CrmContactService#markContactedIfNew}) chạy giữa
     * lúc người gọi còn giữ entity khách chưa lưu; xoá persistence context sẽ tách entity đó và làm mất thay đổi. Người
     * gọi cần deal mới thì {@code entityManager.refresh}.</p>
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmDeal d SET d.stage = :to, d.stageEnteredAt = :now, d.updatedAt = :now, d.closedAt = :closedAt,
                   d.lostReasonCode = :lostCode, d.lostNote = :lostNote
            WHERE d.id = :id AND d.stage = :expected
            """)
    int changeStageIfCurrent(@Param("id") Integer id, @Param("expected") CrmStage expected, @Param("to") CrmStage to,
                             @Param("closedAt") LocalDateTime closedAt, @Param("lostCode") String lostCode,
                             @Param("lostNote") String lostNote, @Param("now") LocalDateTime now);

    /** Đổi nước của account kéo theo deal của nó (phạm vi dữ liệu lọc theo cột này). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmDeal d SET d.country = :country WHERE d.accountId = :accountId AND d.country <> :country")
    int updateCountryByAccount(@Param("accountId") Integer accountId, @Param("country") String country);
}
