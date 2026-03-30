package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Integer> {

    // LINQ: Lessons.Where(l => l.CourseId == courseId).ToListAsync()
    // (từ IScheduleService.GetLessonsByCourseAsync)
    List<Lesson> findByCourseId(Integer courseId);
}
