package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Teacher;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Integer> {

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    Optional<Teacher> findByUserId(Integer userId);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesByUserId(Integer userId);

    @EntityGraph(attributePaths = {"partner"})
    Optional<Teacher> findWithPartnerByUserId(Integer userId);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesById(Integer id);

    List<Teacher> findByPartnerId(Integer partnerId);

    Optional<Teacher> findByEmail(String email);

    /** WHY: Center-aware listing — center sees all teachers under its children. */
    @EntityGraph(attributePaths = {"certificates", "partner"})
    List<Teacher> findByPartnerIdIn(List<Integer> partnerIds);

    /** WHY: Single partner with certs — avoid N+1. */
    @EntityGraph(attributePaths = {"certificates"})
    @Query("SELECT t FROM Teacher t WHERE t.partnerId = :partnerId OR t.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<Teacher> findWithCertificatesByPartnerId(Integer partnerId);

    /** Unassigned teachers — for invitation feature. */
    List<Teacher> findByPartnerIdIsNull();

    /**
     * WHY: System Admin xem toàn bộ teachers cross-partner.
     * Eager fetch partner + certificates để tránh N+1 khi map sang TeacherSummary
     * (toSummary access partner.name + certificates.size).
     */
    @EntityGraph(attributePaths = {"certificates", "partner"})
    @Query("SELECT t FROM Teacher t")
    List<Teacher> findAllWithPartnerAndCertificates();

    Optional<Teacher> findByIdAndPartnerId(Integer id, Integer partnerId);

    // ──── System Admin Aggregate ────
    long countByPartnerId(Integer partnerId);
}

