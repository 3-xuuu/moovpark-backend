package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AcademicService {

    // --- Programs ---
    List<ProgramSummary> getPrograms(Integer partnerId);
    ProgramDetail getProgram(Integer id, Integer partnerId);
    ProgramSummary createProgram(CreateProgramRequest request, MultipartFile image, Integer partnerId);
    ProgramSummary updateProgram(Integer id, UpdateProgramRequest request, MultipartFile image, Integer partnerId);
    void deleteProgram(Integer id, Integer partnerId);

    // --- Courses ---
    List<CourseSummary> getCourses(Integer programId, Integer partnerId);
    CourseDetail getCourse(Integer id, Integer partnerId);
    CourseSummary createCourse(CreateCourseRequest request, MultipartFile file, Integer partnerId);
    CourseSummary updateCourse(Integer id, UpdateCourseRequest request, MultipartFile file, Integer partnerId);
    void deleteCourse(Integer id, Integer partnerId);

    // --- Lessons ---
    List<LessonSummary> getLessons(Integer courseId);
    LessonDetail getLesson(Integer id);
    LessonSummary createLesson(Integer courseId, CreateLessonRequest request);
    LessonSummary updateLesson(Integer id, UpdateLessonRequest request);
    void deleteLesson(Integer id);

    // --- Lesson Attachments ---
    List<AttachmentResponse> getLessonAttachments(Integer lessonId);
    AttachmentResponse addLessonAttachment(Integer lessonId, MultipartFile file, String description);
    void deleteLessonAttachment(Integer attachmentId);
}
