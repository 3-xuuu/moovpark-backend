package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CourseRenewalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/course-renewals")
@RequiredArgsConstructor
@Tag(name = "Course Renewals", description = "Deterministic next-course suggestions for classes about to end; no AI or credit cost")
public class CourseRenewalController {

    private final CourseRenewalService courseRenewalService;
    private final CallerContextService callerContextService;

    @GetMapping("/ending-classes")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','SALES')")
    @Operation(summary = "[WEB] Classes with at most 2 sessions left and next-course suggestions per student")
    public ResponseEntity<List<CourseRenewalService.EndingClass>> endingClasses(@AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(courseRenewalService.endingClasses(caller.rootId(), caller.branchId(), LocalDate.now()));
    }
}
