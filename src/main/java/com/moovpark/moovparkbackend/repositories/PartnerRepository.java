package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<Partner, Integer> {

    // Email da MA HOA (random IV) -> khong so sanh thang cot duoc. Giu NGUYEN ten
    // method cu (default method tu hash) de call site khong doi; dual-path
    // "hash = :h OR cot = :plain" cho row cu chua backfill (xem UserRepository).
    @org.springframework.data.jpa.repository.Query("SELECT p FROM Partner p WHERE (p.emailHash = :hash OR p.email = :plain)")
    Optional<Partner> findByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    default Optional<Partner> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    /** Mọi tenant ROOT (Center/Complex gốc, không phải zone con) — cho AttachmentRetentionJob quét theo plan. */
    java.util.List<Partner> findByParentIdIsNull();

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) > 0 FROM Partner p WHERE (p.emailHash = :hash OR p.email = :plain)")
    boolean existsByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    default boolean existsByEmail(String email) {
        return email != null && existsByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    // ──────────────────── Public Tenant (Subdomain) Queries ────────────────────

    /** Resolve tenant subdomain slug → Partner (public endpoint). */
    @org.springframework.data.jpa.repository.Query("""
        select p from Partner p where p.type = com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER
        and p.status = com.moovpark.moovparkbackend.models.enums.PartnerStatus.ACTIVATE
        and p.parentId is null and p.slug is not null and trim(p.slug) <> ''
        and p.id in :ids
        and (:q = '' or lower(p.name) like lower(concat('%', :q, '%'))
             or lower(p.province) like lower(concat('%', :q, '%')))
        order by p.name, p.id
        """)
    /** @param ids trung tâm còn add-on Talent (FlexibleAddonService.entitledRootIds); không được rỗng */
    org.springframework.data.domain.Page<Partner> findPublicTalentCenters(String q, java.util.Collection<Integer> ids,
                                                                          org.springframework.data.domain.Pageable pageable);

    Optional<Partner> findBySlug(String slug);

    boolean existsBySlug(String slug);

    /**
     * Resolve custom domain (vd "kidsacademy.com") → Partner.
     * Dung boi endpoint public by-domain + Edge Config sync. Domain da normalize
     * ve lowercase o tang service truoc khi luu nen match truc tiep.
     */
    Optional<Partner> findByCustomDomain(String customDomain);

    /** Chan 2 tenant claim cung 1 domain — kiem tra truoc khi assign. */
    boolean existsByCustomDomain(String customDomain);

    Optional<Partner> findByUserId(Integer userId);

    /** Bản batch của {@link #findByUserId}. */
    List<Partner> findByUserIdIn(java.util.Collection<Integer> userIds);

    /** Siblings = cùng parent, loại trừ chính mình. */
    List<Partner> findByParentIdAndIdNot(Integer parentId, Integer excludeId);

    /**
     * Số partner (bất kỳ cây nào) còn trỏ tới 1 URL ảnh QR trong bank_accounts HOẶC
     * pending_bank_accounts. Dùng trước khi xoá file trên storage — xoá 1 file đang được
     * nơi khác tham chiếu là mất QR của họ mà không ai biết (đã xảy ra 2026-09-11).
     */
    @Query(value = """
            SELECT COUNT(*) FROM partners
            WHERE (bank_accounts IS NOT NULL AND bank_accounts LIKE :pattern)
               OR (pending_bank_accounts IS NOT NULL AND pending_bank_accounts LIKE :pattern)
            """, nativeQuery = true)
    long countReferencingQrUrl(@Param("pattern") String pattern);

    @Query("SELECT p.id FROM Partner p WHERE p.parentId = :parentId")
    List<Integer> findIdsByParentId(@Param("parentId") Integer parentId);

    /**
     * Kiem tra {@code id} co la con TRUC TIEP cua {@code parentId} khong.
     * Dung guard branch delegation: root chi duoc gan staff vao chi nhanh con
     * cua chinh no — chan gan cheo sang chuoi khac.
     */
    boolean existsByIdAndParentId(Integer id, Integer parentId);

    List<Partner> findByStatusAndIsTrialFalse(PartnerStatus status);

    /** Fetch partner kèm user — tránh N+1 khi cần thông tin user. */
    @EntityGraph(attributePaths = { "user" })
    Optional<Partner> findWithUserById(Integer id);

    /** Children kèm user info cho danh sách sub-partners. */
    @EntityGraph(attributePaths = { "user" })
    List<Partner> findByParentId(Integer parentId);

    /** Số node con theo cha — thay cho {@code findByParentId(id).size()} trong vòng lặp: [parentId, count]. */
    @Query("SELECT p.parentId, COUNT(p) FROM Partner p WHERE p.parentId IN :ids GROUP BY p.parentId")
    List<Object[]> countChildrenGroupedByParentIdIn(@Param("ids") java.util.Collection<Integer> ids);

    /**
     * Đếm Partner con — dùng enforce partnerQuota khi tạo sub-partner mới.
     * WHY count thay vì load all rồi list.size():
     *   Center có thể có 50+ Partner → tránh load full entity graph chỉ để đếm.
     */
    long countByParentId(Integer parentId);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) > 0 FROM Partner p WHERE (p.emailHash = :hash OR p.email = :plain) AND p.id <> :id")
    boolean existsByEmailHashOrPlainAndIdNot(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain, @org.springframework.data.repository.query.Param("id") Integer id);

    default boolean existsByEmailAndIdNot(String email, Integer id) {
        return email != null && existsByEmailHashOrPlainAndIdNot(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email, id);
    }

    // ──────────────────── System Admin Queries ────────────────────

    /**
     * WHY: List all entities by type — System Admin cần tách CENTER vs PARTNER vs
     * MOOVPASS.
     */
    List<Partner> findByType(PartnerType type);

    // ──────────────────── Talent Lite (V174) ────────────────────

    /** Id các tổ chức Lite đang hoạt động — được hiện tin trên talent mà không cần add-on (TalentPosterAccess). */
    @Query("select p.id from Partner p where p.tenantKind = com.moovpark.moovparkbackend.models.enums.TenantKind.TALENT_LITE"
            + " and p.status = com.moovpark.moovparkbackend.models.enums.PartnerStatus.ACTIVATE")
    List<Integer> findActiveTalentLiteIds();

    /**
     * Tổ chức đã nâng cấp lên MoovOS nhưng còn áp luật Lite (chưa có add-on TALENT_NETWORK, V178): tin của họ vẫn công khai.
     * Danh sách này là ứng viên, TalentPosterAccess lọc thêm các tổ chức đã có add-on.
     */
    @Query("select p.id from Partner p where p.talentLiteRules = true"
            + " and p.status = com.moovpark.moovparkbackend.models.enums.PartnerStatus.ACTIVATE")
    List<Integer> findActiveTalentLiteRulesIds();

    // Tổ chức đã nâng cấp (talentUpgradedAt) vẫn giữ MST / SĐT: không đăng ký Lite mới bằng cùng MST / SĐT để lấy thêm hạn mức.
    @Query("select count(p) > 0 from Partner p where (p.tenantKind = com.moovpark.moovparkbackend.models.enums.TenantKind.TALENT_LITE"
            + " or p.talentUpgradedAt is not null) and p.taxCode = :taxCode")
    boolean existsTalentLiteByTaxCode(@Param("taxCode") String taxCode);

    @Query("select count(p) > 0 from Partner p where (p.tenantKind = com.moovpark.moovparkbackend.models.enums.TenantKind.TALENT_LITE"
            + " or p.talentUpgradedAt is not null) and p.litePhoneHash = :phoneHash")
    boolean existsTalentLiteByPhoneHash(@Param("phoneHash") String phoneHash);

    /** Khoá dòng partner để đếm hạn mức tin Lite không bị hai lần gửi đồng thời cùng lọt. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Partner p where p.id = :id")
    Optional<Partner> lockById(@Param("id") Integer id);

    /** Phân trang theo nhóm loại — CRM email đồng bộ trung tâm theo lô, không nạp cả bảng vào bộ nhớ. */
    org.springframework.data.domain.Page<Partner> findByTypeIn(java.util.Collection<PartnerType> types,
                                                               org.springframework.data.domain.Pageable pageable);

    /** WHY: Đếm partners theo status nhanh hơn load all rồi filter in-memory. */
    long countByTypeAndStatus(PartnerType type, PartnerStatus status);

    long countByType(PartnerType type);

    /**
     * Find expired parent centers.
     * Only query parent centers (parentId IS NULL) because child sub-partners inherit their plan.
     */
    @Query("SELECT p FROM Partner p WHERE p.parentId IS NULL " +
           "AND p.subscriptionExpiry IS NOT NULL " +
           "AND p.subscriptionExpiry < :now " +
           "AND p.planName <> 'Trial'")
    List<Partner> findExpiredCenters(@Param("now") java.time.LocalDateTime now);

    /**
     * Center Trial (gốc, KHÔNG phải zone con) đã hết hạn 1 năm nhưng chưa bị khoá
     * read-only. Riêng khỏi {@link #findExpiredCenters} vì đó chỉ demote gói TRẢ
     * PHÍ hết hạn về Trial (planName <> 'Trial') — Trial hết hạn phải bị KHOÁ,
     * không phải demote (Trial đã là sàn thấp nhất rồi).
     */
    @Query("SELECT p FROM Partner p WHERE p.parentId IS NULL " +
           "AND p.isTrial = true " +
           "AND p.trialLocked = false " +
           "AND p.subscriptionExpiry IS NOT NULL " +
           "AND p.subscriptionExpiry < :now")
    List<Partner> findExpiredUnlockedTrialCenters(@Param("now") java.time.LocalDateTime now);
}
