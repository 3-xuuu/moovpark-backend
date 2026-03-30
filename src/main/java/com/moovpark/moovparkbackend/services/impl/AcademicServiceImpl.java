package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.services.AcademicService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AcademicServiceImpl implements AcademicService {

    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final ObjectMapper objectMapper;

    // --- Programs ---
    @Override
    public List<AcademicProgram> getPrograms(Integer partnerId) {
        return programRepository.findByPartnerId(partnerId);
    }

    @Override
    public AcademicProgram getProgram(Integer id, Integer partnerId) {
        return programRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Program not found for ID: " + id));
    }

    @Override
    @Transactional
    public AcademicProgram createProgram(AcademicProgram program, Integer partnerId) {
        if (program.getName() == null || program.getName().isBlank()) {
            throw new BusinessException("Program name is required.");
        }
        program.setPartnerId(partnerId);
        return programRepository.save(program);
    }

    @Override
    @Transactional
    public AcademicProgram editProgram(AcademicProgram command, Integer partnerId) {
        AcademicProgram program = getProgram(command.getId(), partnerId);
        program.setName(command.getName());
        program.setDescription(command.getDescription());
        return programRepository.save(program);
    }

    @Override
    @Transactional
    public void deleteProgram(Integer id, Integer partnerId) {
        AcademicProgram program = getProgram(id, partnerId);
        programRepository.delete(program);
    }

    // --- Courses ---
    @Override
    public List<Course> getCourses(Integer programId, Integer partnerId) {
        return courseRepository.findByProgramIdAndPartnerId(programId, partnerId);
    }

    @Override
    public Course getCourse(Integer id, Integer partnerId) {
        return courseRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));
    }

    @Override
    @Transactional
    public Course createCourse(Course course, MultipartFile file, String[] activitiesColumns, String activitiesData,
            Integer partnerId) {
        if (course.getTitle() == null || course.getTitle().isBlank()) {
            throw new BusinessException("Title is required.");
        }
        if (activitiesColumns == null || activitiesColumns.length == 0) {
            throw new BusinessException("At least one activity column is required.");
        }

        course.setPartnerId(partnerId);
        course.setContent(buildCourseContent(course.getTitle(), activitiesColumns, activitiesData));
        handleCourseUpload(course, file);

        return courseRepository.save(course);
    }

    @Override
    @Transactional
    public Course editCourse(Course courseCmd, MultipartFile file, String[] activitiesColumns, String activitiesData,
            Integer partnerId) {
        Course existing = getCourse(courseCmd.getId(), partnerId);

        if (courseCmd.getTitle() == null || courseCmd.getTitle().isBlank()) {
            throw new BusinessException("Title is required.");
        }
        if (activitiesColumns == null || activitiesColumns.length == 0) {
            throw new BusinessException("At least one activity column is required.");
        }

        existing.setTitle(courseCmd.getTitle());
        existing.setLevel(courseCmd.getLevel());
        existing.setTotalLessons(courseCmd.getTotalLessons());
        existing.setContent(buildCourseContent(existing.getTitle(), activitiesColumns, activitiesData));

        if (file != null && !file.isEmpty()) {
            // Xóa file cũ nếu có
            if (existing.getFileUrl() != null) {
                deleteFileSilently(existing.getFileUrl());
            }
            handleCourseUpload(existing, file);
        }

        return courseRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteCourse(Integer id, Integer partnerId) {
        Course course = getCourse(id, partnerId);
        if (course.getFileUrl() != null) {
            deleteFileSilently(course.getFileUrl());
        }
        courseRepository.delete(course);
    }

    // --- Helper logic for Course Activities Content ---
    private String buildCourseContent(String title, String[] columns, String activitiesDataJson) {
        List<Map<String, String>> rows = new ArrayList<>();
        if (activitiesDataJson != null && !activitiesDataJson.isBlank()) {
            try {
                String[][] parsedData = objectMapper.readValue(activitiesDataJson, String[][].class);
                for (String[] rowData : parsedData) {
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 0; i < columns.length && i < rowData.length; i++) {
                        row.put(columns[i], rowData[i] != null ? rowData[i] : "");
                    }
                    rows.add(row);
                }
            } catch (Exception ex) {
                throw new BusinessException("Invalid Activities data format: " + ex.getMessage());
            }
        }
        try {
            Map<String, Object> contentMap = new HashMap<>();
            contentMap.put("CourseTitle", title);
            contentMap.put("Activities", Map.of(
                    "Columns", columns,
                    "Rows", rows));
            return objectMapper.writeValueAsString(contentMap);
        } catch (JsonProcessingException e) {
            throw new BusinessException("Cannot serialize course content.");
        }
    }

    private void handleCourseUpload(Course course, MultipartFile file) {
        if (file == null || file.isEmpty())
            return;
        try {
            String dirPath = "wwwroot/course/documents";
            Path uploadDir = Paths.get(dirPath);
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }
            String ext = file.getOriginalFilename() != null && file.getOriginalFilename().contains(".")
                    ? file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf("."))
                    : "";
            String fileName = UUID.randomUUID().toString() + ext;
            Path filePath = uploadDir.resolve(fileName);
            file.transferTo(filePath);
            course.setFileUrl("/course/documents/" + fileName);
        } catch (IOException e) {
            throw new BusinessException("File upload failed: " + e.getMessage());
        }
    }

    private void deleteFileSilently(String relativeUrl) {
        try {
            String sanitizedPath = relativeUrl.startsWith("/") ? relativeUrl.substring(1) : relativeUrl;
            Path path = Paths.get("wwwroot").resolve(sanitizedPath);
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            log.warn("Could not delete old course file: {}", relativeUrl);
        }
    }

    // --- Lessons ---
    @Override
    public List<Lesson> getLessons(Integer courseId, Integer partnerId) {
        // Có thể validate PartnerId thông qua Course, nhưng Repository đã filter
        // CourseId
        return lessonRepository.findByCourseId(courseId);
    }

    @Override
    public Lesson getLesson(Integer id, Integer partnerId) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found"));
    }

    @Override
    @Transactional
    public Lesson createLesson(Lesson lesson, Integer partnerId) {
        if (lesson.getTitle() == null || lesson.getTitle().isBlank()) {
            throw new BusinessException("Title is required for lesson");
        }
        return lessonRepository.save(lesson);
    }

    @Override
    @Transactional
    public Lesson editLesson(Lesson lessonCmd, Integer partnerId) {
        Lesson existing = getLesson(lessonCmd.getId(), partnerId);
        if (lessonCmd.getTitle() == null || lessonCmd.getTitle().isBlank()) {
            throw new BusinessException("Title is required for lesson");
        }
        existing.setTitle(lessonCmd.getTitle());
        existing.setContent(lessonCmd.getContent());
        return lessonRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteLesson(Integer id, Integer partnerId) {
        Lesson lesson = getLesson(id, partnerId);
        lessonRepository.delete(lesson);
    }
}
