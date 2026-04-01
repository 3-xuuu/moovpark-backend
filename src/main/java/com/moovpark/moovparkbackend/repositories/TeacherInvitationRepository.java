package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TeacherInvitation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeacherInvitationRepository extends JpaRepository<TeacherInvitation, Integer> {

    // LINQ: TeacherInvitations.Where(inv => inv.TeacherId == teacherId).Include(inv => inv.Partner)
    @EntityGraph(attributePaths = {"partner"})
    List<TeacherInvitation> findByTeacherIdOrderBySentAtDesc(Integer teacherId);

    // LINQ: TeacherInvitations.FirstOrDefault(i => i.Id == id && i.TeacherId == tid && i.PartnerId == pid)
    Optional<TeacherInvitation> findByIdAndTeacherIdAndPartnerId(
            Integer id, Integer teacherId, Integer partnerId);

    // Kiểm tra teacher đã có invitation pending/accepted với partner chưa
    boolean existsByTeacherIdAndPartnerIdAndStatus(
            Integer teacherId, Integer partnerId, String status);

    // BUG 5 FIX: Tìm invitation/application hiện tại theo teacherId + partnerId
    // Dùng trong applyToPartner() để check trạng thái apply trước đó (không cần invitationId)
    Optional<TeacherInvitation> findByTeacherIdAndPartnerId(Integer teacherId, Integer partnerId);
}
