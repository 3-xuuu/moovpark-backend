package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TeacherRequest;
import com.moovpark.moovparkbackend.models.enums.RequestType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * WHY: Renamed from TeacherInvitationRepository → TeacherRequestRepository
 * sau khi gộp TeacherInvitation + TeacherApplication thành TeacherRequest.
 */
@Repository
public interface TeacherRequestRepository extends JpaRepository<TeacherRequest, Integer> {

    @EntityGraph(attributePaths = {"partner"})
    List<TeacherRequest> findByTeacherIdOrderBySentAtDesc(Integer teacherId);

    Optional<TeacherRequest> findByIdAndTeacherIdAndPartnerId(
            Integer id, Integer teacherId, Integer partnerId);

    boolean existsByTeacherIdAndPartnerIdAndStatus(
            Integer teacherId, Integer partnerId, String status);

    Optional<TeacherRequest> findByTeacherIdAndPartnerId(Integer teacherId, Integer partnerId);

    // Thêm: filter theo request type
    List<TeacherRequest> findByTeacherIdAndRequestTypeOrderBySentAtDesc(
            Integer teacherId, RequestType requestType);
}
