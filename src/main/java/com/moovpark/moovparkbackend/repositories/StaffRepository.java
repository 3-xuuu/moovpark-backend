package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Integer> {

    // --- Single lookups ---

    Optional<Staff> findByUserIdAndPartnerId(Integer userId, Integer partnerId);

    /**
     * Lookup theo ROOT-SCOPE (root + zone con) thay vi exact partnerId.
     *
     * WHY (branch delegation Phase 1): khi staff duoc gan vao zone con
     * (staff.partnerId = zoneId), root admin (callerId = rootId) van phai
     * update/toggle duoc → match ca staff cua chinh root LAN cac zone con.
     * Voi zone admin (callerId = zoneId, khong co con) → chi match staff cua zone
     * → cach ly dung, forward-compatible cho Phase 2.
     */
    // WHY LEFT JOIN (không phải INNER) 3 query bên dưới: nhân sự không tài
    // khoản (userId NULL — Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì, xem
    // Staff.userId) vẫn phải hiện trong màn quản lý /admin/staff. INNER JOIN sẽ
    // âm thầm loại họ khỏi danh sách — admin tưởng mình chưa từng tạo.
    @Query("""
            SELECT s FROM Staff s LEFT JOIN FETCH s.user LEFT JOIN FETCH s.partner
            WHERE s.id = :id
              AND (s.partnerId = :rootId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    Optional<Staff> findByIdAndRootScopeWithUser(@Param("id") Integer id,
                                                 @Param("rootId") Integer rootId);

    // --- List queries (JOIN FETCH user for name/contact + partner for branch name) ---

    @Query("""
            SELECT s FROM Staff s LEFT JOIN FETCH s.user LEFT JOIN FETCH s.partner
            WHERE s.partnerId = :partnerId
               OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY s.createdAt DESC
            """)
    List<Staff> findWithUserByPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * WHY root-scope (root + zone con) thay vi exact partnerId:
     * tab loc theo role tren trang Staff cua root phai thay ca staff chi nhanh,
     * dong bo voi {@link #findWithUserByPartnerId}.
     */
    @Query("""
            SELECT s FROM Staff s LEFT JOIN FETCH s.user LEFT JOIN FETCH s.partner
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.role = :role
            ORDER BY s.createdAt DESC
            """)
    List<Staff> findWithUserByPartnerIdAndRole(@Param("partnerId") Integer partnerId,
                                                @Param("role") StaffRole role);

    @Query("""
            SELECT s FROM Staff s JOIN FETCH s.user
            WHERE s.partnerId = :partnerId AND s.isActive = true
            """)
    List<Staff> findActiveWithUserByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("""
            SELECT s FROM Staff s JOIN FETCH s.user
            WHERE s.partnerId IN :partnerIds AND s.isActive = true
            """)
    List<Staff> findActiveWithUserByPartnerIds(@Param("partnerIds") List<Integer> partnerIds);

    // --- Auth-flow lookups (used by TokenClaimsBuilder, AuthServiceImpl) ---

    @Query("SELECT s FROM Staff s WHERE s.userId = :userId AND s.isActive = true")
    Optional<Staff> findByUserId(@Param("userId") Integer userId);

    /** Bản batch của {@link #findByUserId} — cùng điều kiện {@code isActive = true}. */
    @Query("SELECT s FROM Staff s WHERE s.userId IN :userIds AND s.isActive = true ORDER BY s.id")
    List<Staff> findActiveByUserIdIn(@Param("userIds") java.util.Collection<Integer> userIds);

    /** WHY: Staff không còn field email → tìm qua User.email (SSoT). */
    @Query("SELECT s FROM Staff s JOIN s.user u WHERE (u.emailHash = :hash OR u.email = :plain) AND s.isActive = true")
    Optional<Staff> findByEmailHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    default Optional<Staff> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    // --- Existence checks ---

    boolean existsByUserIdAndPartnerId(Integer userId, Integer partnerId);

    // --- Quota counting (plan_limits enforcement) ---

    /**
     * Dem staff trong pham vi 1 tenant root (root + cac zone con).
     * Mirror scope cua findWithUserByPartnerId — dam bao quota tinh dung "moi
     * trung tam" theo ca cay, khong chi node goi.
     */
    @Query("""
            SELECT COUNT(s) FROM Staff s
            WHERE s.partnerId = :rootId
               OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId)
            """)
    long countByRootScope(@Param("rootId") Integer rootId);
}
