package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyQuiz;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AcademyQuizRepository extends JpaRepository<AcademyQuiz, Integer> {

    Optional<AcademyQuiz> findByLessonId(Integer lessonId);

    /** Bài thi cuối khoá của 1 khoá — null nếu khoá chưa cấu hình final exam. */
    Optional<AcademyQuiz> findByCourseId(Integer courseId);
}
