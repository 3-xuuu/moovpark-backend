package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.*;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AcademicImportService;
import com.moovpark.moovparkbackend.services.AcademicScopeResolver;
import com.moovpark.moovparkbackend.services.AcademicService;
import com.moovpark.moovparkbackend.services.CourseInsightsMetadataService;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/academic")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
@Tag(name = "Academic", description = "Academic Program, Course, and Lesson Management")
public class AcademicController {

    private final AcademicService academicService;
    private final AcademicScopeResolver scopeResolver;
    private final AcademicImportService academicImportService;
    private final CourseInsightsMetadataService courseInsightsMetadataService;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final AttachmentRepository attachmentRepository;

    // ==================== BULK IMPORT (EXCEL) ====================

    @Operation(summary = "Download .xlsx template for bulk academic import (programs/courses/lessons)")
    @GetMapping("/import/template")
    public ResponseEntity<byte[]> downloadImportTemplate(@RequestParam(required = false) String lang) {
        // lang den tu language.store cua FE (?lang=vi|en|zh|th|id|ms) vi apiClient KHONG
        // forward Accept-Language. null/khong ho tro -> service fallback vi.
        byte[] body = academicImportService.buildTemplate(lang);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-academic-template.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(body);
    }

    /**
     * Import cay hoc thuat tu Excel — 2 pha dung chung 1 endpoint:
     *   - commit=false (mac dinh): PREVIEW dry-run, KHONG ghi DB -> tra bao cao tung dong.
     *   - commit=true            : ghi that nhung dong hop le (all-or-nothing trong 1 transaction).
     *
     * WHY 1 endpoint + flag thay vi 2 endpoint?
     *   -> Cung pipeline parse+validate, chi khac buoc persist. Tach 2 endpoint se duplicate
     *      ca contract; flag commit dien dat dung ban chat "dry-run vs apply".
     * WHY re-upload o pha commit (khong cache server-side)?
     *   -> Stateless, khong ton temp-file + TTL. Re-validate luc commit con la diem CONG:
     *      bat duoc thay doi du lieu giua 2 pha (vd admin khac vua tao trung chuong trinh).
     */
    @Operation(summary = "Import academic tree from Excel (commit=false = preview, true = apply)")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BulkImportResult> importAcademic(
            @RequestPart("file") MultipartFile file,
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "false") boolean commit,
            // strict (mac dinh true): con dong loi → KHONG ghi gi, tra rejected=true. false = bo qua dong loi.
            @RequestParam(defaultValue = "true") boolean strict,
            @RequestParam(required = false) String lang,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(academicImportService.importAcademic(file, partnerId,
                new com.moovpark.moovparkbackend.services.ImportOptions(commit, strict, lang, user.getId())));
    }

    /** File goc + cot Ket qua/Ly do tren tung sheet — user sua tai cho roi upload lai. Khong ghi DB. */
    @Operation(summary = "Return the uploaded academic file annotated with per-row import result (no write)")
    @PostMapping(value = "/import/annotated", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> annotatedImportFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String lang,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        byte[] body = academicImportService.buildAnnotatedFile(file, partnerId, lang);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-academic-import-errors.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(body);
    }

    // ==================== PROGRAMS ====================

    @Operation(summary = "Get all programs for a partner")
    @GetMapping("/programs")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<ProgramSummary>> getPrograms(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User user) {
        // Teacher → scope {root ∪ zone-assigned} (membership thuần, không cascade).
        // Admin/staff → scope null → giữ query cũ (cascade cha→con). Xem AcademicScopeResolver.
        List<Integer> scope = scopeResolver.resolveVisiblePartnerIds(user, partnerId);
        return ResponseEntity.ok(scope != null
                ? academicService.getProgramsInScope(scope)
                : academicService.getPrograms(partnerId));
    }

    @Operation(summary = "Get program details with courses")
    @GetMapping("/programs/{id}")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<ProgramDetail> getProgram(
            @PathVariable Integer id, @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        List<Integer> scope = scopeResolver.resolveVisiblePartnerIds(user, partnerId);
        return ResponseEntity.ok(scope != null
                ? academicService.getProgramInScope(id, scope)
                : academicService.getProgram(id, partnerId));
    }

    @Operation(summary = "Create a new program")
    @PostMapping(value = "/programs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProgramSummary> createProgram(
            @Valid @RequestPart("data") CreateProgramRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.createProgram(request, image, partnerId));
    }

    @Operation(summary = "Update an existing program")
    @PutMapping(value = "/programs/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProgramSummary> updateProgram(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateProgramRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(academicService.updateProgram(id, request, image, partnerId));
    }

    @Operation(summary = "Bat/tat hien thi chuong trinh tren trang public")
    @PatchMapping("/programs/{id}/visibility")
    public ResponseEntity<ProgramSummary> toggleProgramVisibility(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(academicService.toggleProgramVisibility(id, partnerId));
    }

    @Operation(summary = "Clone a program with all its courses and lessons")
    @PostMapping("/programs/{id}/clone")
    public ResponseEntity<ProgramSummary> cloneProgram(
            @PathVariable Integer id,
            @Valid @RequestBody CloneProgramRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.cloneProgram(id, request, partnerId));
    }

    @Operation(summary = "Delete a program")
    @DeleteMapping("/programs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProgram(@PathVariable Integer id, @RequestParam Integer partnerId,
                              @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        academicService.deleteProgram(id, partnerId);
    }

    // ==================== COURSES ====================

    @Operation(summary = "Get courses for a program")
    @GetMapping("/programs/{programId}/courses")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<CourseSummary>> getCourses(
            @PathVariable Integer programId, @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        List<Integer> scope = scopeResolver.resolveVisiblePartnerIds(user, partnerId);
        return ResponseEntity.ok(scope != null
                ? academicService.getCoursesInScope(programId, scope)
                : academicService.getCourses(programId, partnerId));
    }

    @Operation(summary = "Get ALL courses in partner scope (flat, for schedule dropdown)")
    @GetMapping("/courses")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<CourseSummary>> getAllCourses(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User user) {
        // Mirror scope của class dropdown: zone → own; root → own+children (findByPartnerId).
        // Teacher → {root ∪ zone-assigned}. KHÔNG promote-to-root (chống leak chuỗi).
        List<Integer> scope = scopeResolver.resolveVisiblePartnerIds(user, partnerId);
        return ResponseEntity.ok(scope != null
                ? academicService.getAllCoursesInScope(scope)
                : academicService.getAllCourses(partnerId));
    }

    @Operation(summary = "Get course details with lessons")
    @GetMapping("/courses/{id}")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<CourseDetail> getCourse(
            @PathVariable Integer id, @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        List<Integer> scope = scopeResolver.resolveVisiblePartnerIds(user, partnerId);
        return ResponseEntity.ok(scope != null
                ? academicService.getCourseInScope(id, scope)
                : academicService.getCourse(id, partnerId));
    }

    @Operation(summary = "Create a course with optional file upload")
    @PostMapping(value = "/courses", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CourseSummary> createCourse(
            @Valid @RequestPart("data") CreateCourseRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.createCourse(request, file, partnerId));
    }

    @Operation(summary = "Update a course with optional file upload")
    @PutMapping(value = "/courses/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CourseSummary> updateCourse(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateCourseRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(academicService.updateCourse(id, request, file, partnerId));
    }

    @Operation(summary = "Replace AI Insights metadata for deterministic course recommendation")
    @PutMapping("/courses/{id}/insights-metadata")
    public ResponseEntity<CourseInsightsMetadata> updateCourseInsightsMetadata(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateCourseInsightsMetadataRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(courseInsightsMetadataService.update(id, partnerId, request));
    }

    @Operation(summary = "Bat/tat hien thi khoa hoc tren trang public")
    @PatchMapping("/courses/{id}/visibility")
    public ResponseEntity<CourseSummary> toggleCourseVisibility(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(academicService.toggleCourseVisibility(id, partnerId));
    }

    @Operation(summary = "Clone a course with all its lessons (optionally into another program)")
    @PostMapping("/courses/{id}/clone")
    public ResponseEntity<CourseSummary> cloneCourse(
            @PathVariable Integer id,
            @Valid @RequestBody CloneCourseRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.cloneCourse(id, request, partnerId));
    }

    @Operation(summary = "Delete a course")
    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(@PathVariable Integer id, @RequestParam Integer partnerId,
                             @AuthenticationPrincipal User user) {
        partnerId = scopeResolver.resolveWritablePartnerId(user, partnerId);
        academicService.deleteCourse(id, partnerId);
    }

    // ==================== LESSONS ====================

    @Operation(summary = "Get lessons for a course")
    @GetMapping("/courses/{courseId}/lessons")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<LessonSummary>> getLessons(@PathVariable Integer courseId,
                                                          @AuthenticationPrincipal User user) {
        assertCourseVisible(user, courseId);
        return ResponseEntity.ok(academicService.getLessons(courseId));
    }

    @Operation(summary = "Get lesson details with attachments")
    @GetMapping("/lessons/{id}")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<LessonDetail> getLesson(@PathVariable Integer id,
                                                  @AuthenticationPrincipal User user) {
        assertLessonVisible(user, id);
        return ResponseEntity.ok(academicService.getLesson(id));
    }

    @Operation(summary = "Create a lesson under a course")
    @PostMapping("/courses/{courseId}/lessons")
    public ResponseEntity<LessonSummary> createLesson(
            @PathVariable Integer courseId, @Valid @RequestBody CreateLessonRequest request,
            @AuthenticationPrincipal User user) {
        assertCourseWritable(user, courseId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.createLesson(courseId, request));
    }

    @Operation(summary = "Update a lesson")
    @PutMapping("/lessons/{id}")
    public ResponseEntity<LessonSummary> updateLesson(
            @PathVariable Integer id, @Valid @RequestBody UpdateLessonRequest request,
            @AuthenticationPrincipal User user) {
        assertLessonWritable(user, id);
        return ResponseEntity.ok(academicService.updateLesson(id, request));
    }

    @Operation(summary = "Bat/tat hien thi bai hoc tren trang public")
    @PatchMapping("/lessons/{id}/visibility")
    public ResponseEntity<LessonSummary> toggleLessonVisibility(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        // Cung guard voi update/delete: bai hoc nam ngoai pham vi cua user thi khong duoc dong toi.
        assertLessonWritable(user, id);
        return ResponseEntity.ok(academicService.toggleLessonVisibility(id));
    }

    @Operation(summary = "Delete a lesson and its attachments")
    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        assertLessonWritable(user, id);
        academicService.deleteLesson(id);
    }

    // ==================== LESSON ATTACHMENTS ====================

    @Operation(summary = "Get all attachments for a lesson")
    @GetMapping("/lessons/{lessonId}/attachments")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<AttachmentResponse>> getLessonAttachments(
            @PathVariable Integer lessonId, @AuthenticationPrincipal User user) {
        assertLessonVisible(user, lessonId);
        return ResponseEntity.ok(academicService.getLessonAttachments(lessonId));
    }

    @Operation(summary = "Upload an attachment to a lesson")
    @PostMapping(value = "/lessons/{lessonId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentResponse> addLessonAttachment(
            @PathVariable Integer lessonId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String description,
            @AuthenticationPrincipal User user) {
        assertLessonWritable(user, lessonId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academicService.addLessonAttachment(lessonId, file, description));
    }

    @Operation(summary = "Delete an attachment")
    @DeleteMapping("/attachments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLessonAttachment(@PathVariable Integer id,
                                       @AuthenticationPrincipal User user) {
        var attachment = attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + id));
        if (attachment.getAttachableType() != AttachableType.LESSON) {
            throw new ForbiddenException("Attachment is not an academic lesson attachment.");
        }
        assertLessonWritable(user, attachment.getAttachableId());
        academicService.deleteLessonAttachment(id);
    }

    private void assertCourseVisible(User user, Integer courseId) {
        var course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        List<Integer> visibleIds = scopeResolver.resolveVisiblePartnerIds(user, course.getPartnerId());
        if (visibleIds == null || !visibleIds.contains(course.getPartnerId())) {
            throw new ForbiddenException("Academic resource is outside your tenant scope.");
        }
    }

    private void assertLessonVisible(User user, Integer lessonId) {
        var lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));
        assertCourseVisible(user, lesson.getCourseId());
    }

    /**
     * Ghi bài học / tệp đính kèm: như xem, cộng chốt ghi của chương trình-khoá học — gồm luật P4.3
     * (§11.3 luật 3): người ở root không ghi vào khoá học của đơn vị do đối tác vận hành.
     */
    private void assertCourseWritable(User user, Integer courseId) {
        assertCourseVisible(user, courseId);
        var course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + courseId));
        scopeResolver.resolveWritablePartnerId(user, course.getPartnerId());
    }

    private void assertLessonWritable(User user, Integer lessonId) {
        var lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonId));
        assertCourseWritable(user, lesson.getCourseId());
    }
}
