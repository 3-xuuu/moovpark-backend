package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lesson;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AcademicService {
    // --- Programs ---
    List<AcademicProgram> getPrograms(Integer partnerId);
    AcademicProgram getProgram(Integer id, Integer partnerId);
    AcademicProgram createProgram(AcademicProgram program, Integer partnerId);
    AcademicProgram editProgram(AcademicProgram program, Integer partnerId);
    void deleteProgram(Integer id, Integer partnerId);

    // --- Courses ---
    List<Course> getCourses(Integer programId, Integer partnerId);
    Course getCourse(Integer id, Integer partnerId);
    Course createCourse(Course course, MultipartFile file, String[] activitiesColumns, String activitiesData, Integer partnerId);
    Course editCourse(Course course, MultipartFile file, String[] activitiesColumns, String activitiesData, Integer partnerId);
    void deleteCourse(Integer id, Integer partnerId);

    // --- Lessons ---
    List<Lesson> getLessons(Integer courseId, Integer partnerId);
    Lesson getLesson(Integer id, Integer partnerId);
    Lesson createLesson(Lesson lesson, Integer partnerId);
    Lesson editLesson(Lesson lesson, Integer partnerId);
    void deleteLesson(Integer id, Integer partnerId);
}
