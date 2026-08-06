package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademyEnrollmentRepository extends JpaRepository<AcademyEnrollment, Integer> {

    Optional<AcademyEnrollment> findByUserIdAndCourseId(Integer userId, Integer courseId);

    List<AcademyEnrollment> findByUserIdOrderByUpdatedAtDesc(Integer userId);

    /** Báo cáo "trung tâm X đã đào tạo ai" — nhờ cột partnerId denorm nên không join ngược. */
    List<AcademyEnrollment> findByPartnerIdAndCourseId(Integer partnerId, Integer courseId);

    List<AcademyEnrollment> findByCourseId(Integer courseId);
}
