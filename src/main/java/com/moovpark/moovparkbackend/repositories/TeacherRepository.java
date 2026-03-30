package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Teacher;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository Teacher.
 * WHY @EntityGraph: tránh N+1 khi load Teacher kèm Certificates (thay vì .Include() kiểu EF Core).
 */
@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Integer> {

    // LINQ: Teachers.FirstOrDefault(t => t.UserId == userId)
    Optional<Teacher> findByUserId(String userId);

    // LINQ: Teachers.Include(t => t.Certificates).FirstOrDefaultAsync(t => t.UserId == userId)
    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesByUserId(String userId);

    // LINQ: Teachers.Include(t => t.Partner).FirstOrDefault(t => t.UserId == userId)
    @EntityGraph(attributePaths = {"partner"})
    Optional<Teacher> findWithPartnerByUserId(String userId);

    // LINQ: Teachers.Include(t => t.Certificates).FirstOrDefault(t => t.Id == id)
    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesById(Integer id);

    // LINQ: Teachers.Where(t => t.PartnerId == partnerId)
    List<Teacher> findByPartnerId(Integer partnerId);

    // LINQ: Teachers.FirstOrDefault(s => s.email == email)
    Optional<Teacher> findByEmail(String email);
}
