package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ParentConsentRequests.SelfRecord;
import com.moovpark.moovparkbackend.dto.request.ParentConsentRequests.StaffRecord;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ParentConsentService;
import com.moovpark.moovparkbackend.services.ParentConsentService.ConsentState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Đồng ý xử lý dữ liệu theo từng mục đích (audit A13-01/Q37). Phụ huynh tự đặt trên app; nhân viên nhập hộ phiếu giấy. */
@RestController
@RequiredArgsConstructor
@Tag(name = "Data processing consent", description = "Per-purpose consent for children's data")
public class ParentConsentController {

    private final ParentConsentService service;
    private final AppIdentityGuard identityGuard;
    private final CallerContextService callerContextService;

    @Operation(summary = "Current consent of the parent for each processing purpose")
    @GetMapping("/api/app/consents")
    @PreAuthorize("hasRole('PARENT')")
    public List<ConsentState> mine(@AuthenticationPrincipal User user) {
        return service.status(identityGuard.requireParent(user, null).getId());
    }

    @Operation(summary = "The parent gives or withdraws consent for one or more purposes")
    @PutMapping("/api/app/consents")
    @PreAuthorize("hasRole('PARENT')")
    public List<ConsentState> setMine(@Valid @RequestBody SelfRecord request, @AuthenticationPrincipal User user) {
        // Vận hành học tập là điều kiện để con học: rút thì phải rút ghi danh, không rút bằng một cái tick.
        if (Boolean.FALSE.equals(request.consents().get(ConsentPurpose.LEARNING_OPERATIONS))) {
            throw new BusinessException("CONSENT_REQUIRED_FOR_ENROLMENT",
                    "Learning operations consent is required while a child is enrolled. Ask the school to end the enrolment instead.");
        }
        Integer parentId = identityGuard.requireParent(user, null).getId();
        request.consents().forEach((purpose, granted) ->
                service.record(parentId, purpose, Boolean.TRUE.equals(granted), "APP", request.noticeVersion(), null));
        return service.status(parentId);
    }

    @Operation(summary = "Staff records consent the parent gave on a paper form or in person")
    @PutMapping("/api/partner/enrollments/parents/{parentId}/consents")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<ConsentState> staffRecord(@PathVariable Integer parentId, @Valid @RequestBody StaffRecord request,
                                          @AuthenticationPrincipal User user) {
        String source = request.source() == null ? "PAPER" : request.source();
        return service.recordByStaff(parentId, request.consents(), source, request.noticeVersion(),
                callerContextService.resolve(user).rootId(), user.getId());
    }

    @Operation(summary = "Staff reads the consent state of a parent of the school")
    @GetMapping("/api/partner/enrollments/parents/{parentId}/consents")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<ConsentState> staffRead(@PathVariable Integer parentId, @AuthenticationPrincipal User user) {
        return service.statusByStaff(parentId, callerContextService.resolve(user).rootId());
    }
}
