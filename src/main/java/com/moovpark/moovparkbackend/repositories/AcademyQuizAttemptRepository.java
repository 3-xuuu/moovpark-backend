package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyQuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AcademyQuizAttemptRepository extends JpaRepository<AcademyQuizAttempt, Integer> {

    List<AcademyQuizAttempt> findByEnrollmentIdAndQuizIdOrderByIdDesc(Integer enrollmentId, Integer quizId);

    long countByEnrollmentIdAndQuizId(Integer enrollmentId, Integer quizId);
}
