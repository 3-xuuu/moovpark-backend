package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ReviewResponses.*;
import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;
import com.moovpark.moovparkbackend.services.ReviewService;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.models.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * ReviewController — phụ huynh đánh giá (sao 1-5 + nhận xét) SESSION/CLASS/TEACHER.
 *
 * <ul>
 *   <li><b>[APP]</b> {@code /api/app/reviews/**} — family submit/mine + teacher xem
 *       (MOBILE_APP_ROUTES = TEACHER+PARENT, scope ở service).</li>
 *   <li><b>[WEB]</b> {@code /api/reviews/by-partner} — admin/center dashboard.</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Reviews", description = "Parent reviews & ratings")
public class ReviewController {

    private final ReviewService reviewService;
    private final AppIdentityGuard identityGuard;
    private final TeacherRepository teacherRepository;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final CallerContextService callerContextService;

    /** [APP] Phụ huynh gửi/sửa đánh giá. */
    @Operation(summary = "[APP] Parent submits/updates a review")
    @PostMapping("/api/app/reviews")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> submit(@Valid @RequestBody ReviewSubmitRequest req,
                                    @AuthenticationPrincipal User user) {
        try {
            var parent = identityGuard.requireParent(user, req.parentId());
            identityGuard.requireChild(parent, req.studentId());
            ReviewItem item = reviewService.submit(
                    parent.getId(), req.studentId(), req.targetType(), req.targetId(),
                    req.rating(), req.comment(), req.partnerId());
            return ResponseEntity.ok(item);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /** [APP] Review hiện tại của 1 con cho 1 target — seed form sửa. */
    @Operation(summary = "[APP] Get parent's own review for a target")
    @GetMapping("/api/app/reviews/mine")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> mine(@RequestParam Integer parentId,
                                  @RequestParam Integer studentId,
                                  @RequestParam ReviewTargetType targetType,
                                  @RequestParam Integer targetId,
                                  @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        identityGuard.requireChild(parent, studentId);
        MyReview r = reviewService.getMine(parent.getId(), studentId, targetType, targetId);
        // null = chưa đánh giá → trả {} cho FE dễ check (không 404).
        return ResponseEntity.ok(r != null ? r : Map.of());
    }

    /** [APP] Summary + list review của 1 target (teacher/admin xem chi tiết). */
    @Operation(summary = "[APP] List reviews for a target")
    @GetMapping("/api/app/reviews/target")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<ReviewList> forTarget(@RequestParam ReviewTargetType targetType,
                                                @RequestParam Integer targetId,
                                                @AuthenticationPrincipal User user) {
        Integer teacherId = requireTeacher(user);
        assertTeacherOwnsReviewTarget(teacherId, targetType, targetId);
        return ResponseEntity.ok(reviewService.forTarget(targetType, targetId));
    }

    /** [APP] Tổng hợp review liên quan 1 GV (chính GV + lớp + buổi GV dạy). */
    @Operation(summary = "[APP] Aggregated reviews for a teacher")
    @GetMapping("/api/app/reviews/teacher/{teacherId}")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<ReviewList> forTeacher(@PathVariable Integer teacherId,
                                                 @AuthenticationPrincipal User user) {
        if (!requireTeacher(user).equals(teacherId)) {
            throw new ForbiddenException("Teachers may only view reviews related to themselves.");
        }
        return ResponseEntity.ok(reviewService.forTeacher(teacherId));
    }

    /** [WEB] Toàn bộ review của 1 root tenant — admin dashboard. */
    @Operation(summary = "[WEB] All reviews for a tenant (admin)")
    @GetMapping("/api/reviews/by-partner")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','RECEPTION')")
    public ResponseEntity<ReviewList> byPartner(@RequestParam(required = false) Integer branchId,
                                                @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        Integer target = branchId != null ? branchId : context.partnerId();
        if (!context.visiblePartnerIds().contains(target)) {
            throw new ForbiddenException("Review branch is outside your visible scope.");
        }
        return ResponseEntity.ok(reviewService.forPartner(target));
    }

    /** Body submit. rating 1..5 bắt buộc; comment optional. */
    public record ReviewSubmitRequest(
            @NotNull Integer parentId,
            @NotNull Integer studentId,
            @NotNull ReviewTargetType targetType,
            @NotNull Integer targetId,
            @Min(1) @Max(5) int rating,
            String comment,
            @NotNull Integer partnerId
    ) {}

    private Integer requireTeacher(User user) {
        return teacherRepository.findByUserId(user.getId()).map(teacher -> teacher.getId())
                .orElseThrow(() -> new ForbiddenException("Only teachers may view detailed reviews."));
    }

    private void assertTeacherOwnsReviewTarget(Integer teacherId, ReviewTargetType type, Integer targetId) {
        boolean allowed = switch (type) {
            case TEACHER -> teacherId.equals(targetId);
            case CLASS -> classRepository.findById(targetId)
                    .map(clazz -> teacherId.equals(clazz.getTeacherId())
                            || scheduleRepository.existsByClassIdAndTeacherId(targetId, teacherId))
                    .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + targetId));
            case SESSION -> scheduleRepository.findById(targetId)
                    .map(schedule -> teacherId.equals(schedule.getTeacherId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Schedule not found: " + targetId));
        };
        if (!allowed) {
            throw new ForbiddenException("Review target is outside the teacher's assignments.");
        }
    }
}
