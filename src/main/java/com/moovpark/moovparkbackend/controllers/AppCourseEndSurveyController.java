package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CourseEndSurveyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/app/course-end-surveys")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PARENT')")
@Tag(name = "Parent Course-End Surveys", description = "Three-question survey sent when a child's class ends")
public class AppCourseEndSurveyController {

    private final CourseEndSurveyService courseEndSurveyService;
    private final CallerContextService callerContextService;

    @GetMapping("/pending")
    @Operation(summary = "[APP/FAMILY WEB] Open course-end surveys for the signed-in parent")
    public ResponseEntity<List<CourseEndSurveyService.PendingSurvey>> pending(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(courseEndSurveyService.pendingForParent(parentId(user), LocalDateTime.now()));
    }

    @PostMapping("/{surveyId}/answer")
    @Operation(summary = "[APP/FAMILY WEB] Answer one course-end survey (once)")
    public ResponseEntity<CourseEndSurveyService.PendingSurvey> answer(@PathVariable Integer surveyId,
                                                                       @RequestBody CourseEndSurveyService.Answer answer,
                                                                       @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(courseEndSurveyService.answer(surveyId, parentId(user), answer, LocalDateTime.now()));
    }

    private Integer parentId(User user) {
        CallerContext caller = callerContextService.resolve(user);
        if (caller.parentId() == null) throw new ForbiddenException("Parent account required.");
        return caller.parentId();
    }
}
