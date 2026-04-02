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

        Optional<Staff> findByUserId(Integer userId);

        Optional<Staff> findByEmail(String email);

        List<Staff> findByPartnerIdAndIsActiveTrue(Integer partnerId);

        @Query("""
                SELECT s FROM Staff s
                WHERE s.partnerId IN :partnerIds AND s.isActive = true
                """)
        List<Staff> findActiveByPartnerIds(@Param("partnerIds") List<Integer> partnerIds);

        // WHY: Thay thế CenterId bằng ParentId (Aggregate Root).
        @Query("""
                SELECT s FROM Staff s
                WHERE s.partner.parent.id = :parentId
                """)
        List<Staff> findByParentId(@Param("parentId") Integer parentId);

        List<Staff> findByPartnerId(Integer partnerId);
}
