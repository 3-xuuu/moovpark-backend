package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AppClassResponses.OpenClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppClassBrowseService;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AppClassController — phu huynh duyet lop dang mo de tu dang ky (Pha 3).
 *
 * <p>Ghep not manh con thieu cua vong tu phuc vu: {@code POST /api/app/registrations}
 * da ton tai tu lau nhung khong client nao goi duoc vi app khong co duong nao BIET
 * lop nao dang mo.</p>
 */
@RestController
@RequestMapping("/api/app/classes")
@RequiredArgsConstructor
@Tag(name = "App - Classes", description = "Parent browses open classes to register (Pha 3)")
public class AppClassController {

    private final AppClassBrowseService classBrowseService;
    private final AppIdentityGuard identityGuard;

    /**
     * WHY nhan CA parentId lan studentId thay vi suy studentId tu token?
     * -> Mot phu huynh co nhieu con, va lop hop le phu thuoc vao CHINH hoc vien
     *    (rootTenantId cua tung be). Mirror dung cach AppRegistrationController da
     *    lam: guard xac thuc parent thuoc token, roi xac thuc be thuoc parent do.
     */
    @Operation(summary = "Lop dang mo nhan dang ky cho 1 hoc vien, kem gia hoc phi")
    @GetMapping("/open")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<OpenClass>> listOpen(
            @RequestParam Integer parentId,
            @RequestParam Integer studentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        identityGuard.requireChild(parent, studentId);
        return ResponseEntity.ok(classBrowseService.listOpenClassesForStudent(studentId));
    }
}
