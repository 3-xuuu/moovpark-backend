package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CustomFieldRequests.FieldRequest;
import com.moovpark.moovparkbackend.dto.response.CustomFieldResponses.FieldDto;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CustomFieldService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Trường tuỳ biến của phiếu kỳ (docs/HOC_BA_DIEN_TU_PLAN.md §3.7e). Thuộc trung tâm mẹ: mọi nhân sự và giáo viên của chuỗi đọc được
 * (để hiện ô nhập), chỉ trung tâm mẹ (chủ + học vụ) định nghĩa.
 */
@RestController
@RequestMapping("/api/custom-field-defs")
@RequiredArgsConstructor
@Tag(name = "Report custom fields", description = "Extra fields printed on period report cards")
public class CustomFieldController {

    private static final String READERS = "hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')";
    private static final String WRITERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";

    private final CustomFieldService fieldService;
    private final CallerContextService callerContextService;

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Report fields of the center; inactive ones only for head office with includeInactive=true")
    @GetMapping
    public List<FieldDto> list(@RequestParam(defaultValue = "false") boolean includeInactive, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        boolean head = ctx.persona() == Persona.ROOT_OWNER || ctx.persona() == Persona.ROOT_STAFF;
        return fieldService.list(callerContextService.templateScope(ctx).rootTenantId(), includeInactive && head);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Define a report field")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FieldDto create(@Valid @RequestBody FieldRequest request, @AuthenticationPrincipal User user) {
        return fieldService.create(headOffice(user).rootId(), request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Edit a report field (label, options, required, order, active); code and type never change")
    @PutMapping("/{id}")
    public FieldDto update(@PathVariable Integer id, @Valid @RequestBody FieldRequest request, @AuthenticationPrincipal User user) {
        return fieldService.update(headOffice(user).rootId(), id, request);
    }

    private CallerContext headOffice(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.persona() != Persona.ROOT_OWNER && ctx.persona() != Persona.ROOT_STAFF) {
            throw new ForbiddenException("Only the head office of the center can change report fields.");
        }
        return ctx;
    }
}
