package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Integer> {

    List<Lesson> findByCourseId(Integer courseId);

    /** Batch cho public landing — lay lesson cua nhieu course 1 query (tranh N+1). */
    List<Lesson> findByCourseIdIn(List<Integer> courseIds);
}
