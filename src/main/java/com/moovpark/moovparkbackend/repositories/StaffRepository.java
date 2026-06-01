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

    @Query("""
            SELECT s FROM Staff s JOIN FETCH s.user
            WHERE s.id = :id AND s.partnerId = :partnerId
            """)
    Optional<Staff> findByIdAndPartnerIdWithUser(@Param("id") Integer id,
                                                  @Param("partnerId") Integer partnerId);

    // --- List queries (always JOIN FETCH user for name/contact) ---

    @Query("""
            SELECT s FROM Staff s JOIN FETCH s.user
            WHERE s.partnerId = :partnerId
               OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY s.createdAt DESC
            """)
    List<Staff> findWithUserByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("""
            SELECT s FROM Staff s JOIN FETCH s.user
            WHERE s.partnerId = :partnerId AND s.role = :role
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

    /** WHY: Staff không còn field email → tìm qua User.email (SSoT). */
    @Query("SELECT s FROM Staff s JOIN s.user u WHERE u.email = :email AND s.isActive = true")
    Optional<Staff> findByEmail(@Param("email") String email);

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
