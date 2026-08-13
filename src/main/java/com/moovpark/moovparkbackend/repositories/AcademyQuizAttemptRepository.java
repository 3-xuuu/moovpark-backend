package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyQuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AcademyQuizAttemptRepository extends JpaRepository<AcademyQuizAttempt, Integer> {

    List<AcademyQuizAttempt> findByEnrollmentIdAndQuizIdOrderByIdDesc(Integer enrollmentId, Integer quizId);

    long countByEnrollmentIdAndQuizId(Integer enrollmentId, Integer quizId);

    boolean existsByEnrollmentIdAndQuizIdAndPassedTrue(Integer enrollmentId, Integer quizId);

    /** Điểm cao nhất từng làm (đạt hay chưa) — hiển thị lại cho học viên khi mở lại bài. */
    java.util.Optional<AcademyQuizAttempt> findFirstByEnrollmentIdAndQuizIdOrderByScoreDesc(
            Integer enrollmentId, Integer quizId);

    /** Lượt đạt điểm cao nhất — dùng snapshot điểm final exam lên chứng chỉ. */
    java.util.Optional<AcademyQuizAttempt> findFirstByEnrollmentIdAndQuizIdAndPassedTrueOrderByScoreDesc(
            Integer enrollmentId, Integer quizId);
}
