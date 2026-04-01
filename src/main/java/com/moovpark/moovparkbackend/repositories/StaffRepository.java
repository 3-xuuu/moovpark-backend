package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Integer> {

    Optional<Staff> findByUserId(String userId);

    // Dùng trong AuthService.resetPasswordWithLink() — tránh findAll() N+1 bug
    Optional<Staff> findByEmail(String email);

    // LINQ: Staffs.Where(s => s.PartnerId == partnerId && s.isActive)
    List<Staff> findByPartnerIdAndIsActiveTrue(Integer partnerId);

    // LINQ: Center scope — Staffs.Where(s => s.PartnerId IN partnerIds && s.isActive)
    @Query("""
            SELECT s FROM Staff s
            WHERE s.partnerId IN :partnerIds AND s.isActive = true
            """)
    List<Staff> findActiveByPartnerIds(@Param("partnerIds") List<Integer> partnerIds);

    // LINQ: Staffs.Where(s => s.Partner.CenterId == centerId)
    @Query("""
            SELECT s FROM Staff s
            WHERE s.partner.center.id = :centerId
            """)
    List<Staff> findByCenterId(@Param("centerId") Integer centerId);

    List<Staff> findByPartnerId(Integer partnerId);
}
