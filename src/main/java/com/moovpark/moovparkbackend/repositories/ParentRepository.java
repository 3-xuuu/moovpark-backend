package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Parent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParentRepository extends JpaRepository<Parent, Integer> {

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId (JWT Identity).
    Optional<Parent> findByUserId(Integer userId);

    List<Parent> findByPhoneHash(String phoneHash);

    /** Bản batch của {@link #findByUserId} — tra tên nhiều người gửi chat trong 1 câu. */
    List<Parent> findByUserIdInOrderByIdAsc(java.util.Collection<Integer> userIds);

    @EntityGraph(attributePaths = {"partner"})
    Optional<Parent> findWithPartnerByUserId(Integer userId);

    /** Email da ma hoa -> tra qua emailHash; ve plain cho row cu chua backfill (xem UserRepository). */
    @org.springframework.data.jpa.repository.Query("SELECT p FROM Parent p WHERE p.emailHash = :hash OR p.email = :plain")
    Optional<Parent> findByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash,
                                            @org.springframework.data.repository.query.Param("plain") String plain);

    default Optional<Parent> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    @org.springframework.data.jpa.repository.Query("SELECT p FROM Parent p WHERE p.partnerId = :partnerId OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId)")
    List<Parent> findByPartnerId(@org.springframework.data.repository.query.Param("partnerId") Integer partnerId);

    List<Parent> findByPartnerIdAndIdIn(Integer partnerId, List<Integer> parentIds);

    /**
     * Search phu huynh trong tenant (root + zone con) theo ten/phone/email, GIOI HAN top-N.
     *
     * WHY tach khoi findByPartnerId (load het)?
     *   -> Dropdown chon phu huynh khi tenant co hang nghin PH se nang neu load het.
     *      Typeahead: chi keo top-N khop tu khoa (Pageable = limit). Cung scope OR
     *      (tenant + zone con) nhu findByPartnerId de khong lech quyen.
     */
    @Query("""
            SELECT p FROM Parent p
            WHERE (p.partnerId = :partnerId
                   OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:phoneHash <> '' AND p.phoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND p.phoneTail LIKE CONCAT('%', :phoneTail)) OR
                   (:emailHash <> '' AND p.emailHash = :emailHash))
            ORDER BY p.fullName ASC
            """)
    List<Parent> searchByPartnerId(@Param("partnerId") Integer partnerId,
                                   @Param("search") String search,
                                   @Param("phoneHash") String phoneHash,
                                   @Param("phoneTail") String phoneTail,
                                   @Param("emailHash") String emailHash,
                                   Pageable pageable);

    /**
     * Phụ huynh thuộc tenant (root + zone con) mà tài khoản CHƯA kích hoạt
     * (users.is_active=false) — màn in mã kích hoạt sau import. JOIN theo userId vì
     * Parent.user là mapping read-only (insertable=false).
     */
    @Query("""
            SELECT p FROM Parent p JOIN User u ON u.id = p.userId
            WHERE (p.partnerId = :partnerId
                   OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId))
              AND u.isActive = false
            ORDER BY p.createdAt DESC
            """)
    List<Parent> findPendingActivationByPartnerId(@Param("partnerId") Integer partnerId);
}
