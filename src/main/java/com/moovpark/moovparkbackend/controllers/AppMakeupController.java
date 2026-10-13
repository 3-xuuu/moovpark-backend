package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.MakeupBookRequest;
import com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupOption;
import com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.MakeupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Học bù cho phụ huynh trên app (docs/VONG_DOI_HOC_VIEN_PLAN.md L2): xem quyền học bù của con, chọn buổi, đặt và bỏ đặt.
 * Mọi quyền được kiểm là của con mình trước khi đụng tới ({@code 404} nếu không, để không lộ quyền của nhà khác).
 */
@RestController
@RequestMapping("/api/app/makeup")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PARENT')")
@Tag(name = "App - Makeup", description = "Parent books makeup sessions for a child")
public class AppMakeupController {

    private final MakeupService makeupService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Makeup rights of a child")
    @GetMapping("/students/{studentId}/rights")
    public List<MakeupRightDto> rights(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        identityGuard.requireChild(parent, studentId);
        return makeupService.rightsOf(studentId);
    }

    @Operation(summary = "Sessions a makeup right can be booked into")
    @GetMapping("/rights/{id}/options")
    public List<MakeupOption> options(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        makeupService.rightOfParent(id, parent.getId());
        return makeupService.options(id);
    }

    @Operation(summary = "Book a makeup right into a session")
    @PostMapping("/rights/{id}/book")
    public MakeupRightDto book(@PathVariable Integer id, @Valid @RequestBody MakeupBookRequest request,
                               @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        makeupService.rightOfParent(id, parent.getId());
        return makeupService.book(id, request.scheduleId(), false);
    }

    @Operation(summary = "Cancel a makeup booking before the session starts")
    @DeleteMapping("/rights/{id}/booking")
    public MakeupRightDto cancel(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        makeupService.rightOfParent(id, parent.getId());
        return makeupService.cancelBooking(id);
    }
}
