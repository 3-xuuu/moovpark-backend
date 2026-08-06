package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyQuiz;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AcademyQuizRepository extends JpaRepository<AcademyQuiz, Integer> {

    Optional<AcademyQuiz> findByLessonId(Integer lessonId);
}
