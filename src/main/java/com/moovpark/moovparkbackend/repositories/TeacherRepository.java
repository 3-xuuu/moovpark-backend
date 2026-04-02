package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Teacher;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
