package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EnrollmentTerms;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Điều khoản của một ghi danh (A11-02/C3): chính sách phụ huynh đã đăng ký theo — bản chụp lúc tạo đơn — kèm phiên bản và việc
 * đã chấp nhận hay chưa. Phụ huynh xem của con mình; nhân viên xem của học viên trong phạm vi của họ.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Enrollment terms", description = "The policy terms an enrollment was signed under")
public class EnrollmentTermsController {

    private static final String STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";

    private final EnrollmentTerms terms;
    private final AppIdentityGuard identityGuard;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final StudentScopeGuard studentScopeGuard;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;

    /**
     * @param preContract true khi ghi danh không có bản chụp (đơn trước khi có điều khoản): {@code policy} là chính sách hiện hành
     * @param accepted    phụ huynh đã bấm chấp nhận điều khoản của đơn này chưa
     */
    public record TermsDto(Integer registrationRequestId, String termsVersion, boolean preContract, boolean accepted,
                           LocalDateTime acceptedAt, JsonNode policy) {}

    @Operation(summary = "Terms the child's enrollment was signed under")
    @GetMapping("/api/app/students/{studentId}/classes/{classId}/terms")
    @PreAuthorize("hasRole('PARENT')")
    public TermsDto parent(@PathVariable Integer studentId, @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        identityGuard.requireChild(identityGuard.requireParent(user, null), studentId);
        return describe(studentId, classId);
    }

    @Operation(summary = "Terms a student's enrollment was signed under (staff of the school)")
    @GetMapping("/api/partner/enrollments/students/{studentId}/classes/{classId}/terms")
    @PreAuthorize(STAFF)
    public TermsDto staff(@PathVariable Integer studentId, @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer branchId = ctx.isRootNode() ? null : ctx.partnerId();
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_STUDENTS);
        studentScopeGuard.assertInScope(studentId, ctx.rootId(), branchId);
        return describe(studentId, classId);
    }

    private TermsDto describe(Integer studentId, Integer classId) {
        ClassEntity clazz = classRepository.findById(classId).orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        studentClassRepository.findByStudentIdAndClassId(studentId, classId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found."));
        Integer rootId = partnerRepository.findById(clazz.getPartnerId())
                .map(com.moovpark.moovparkbackend.models.Partner::resolveTenantRootId).orElse(null);
        Integer branchId = rootId != null && !rootId.equals(clazz.getPartnerId()) ? clazz.getPartnerId() : null;
        EnrollmentTerms.View view = terms.of(studentId, classId, rootId, branchId, clazz.getCourseId());
        var registration = view.registrationRequestId() == null ? null
                : registrationRepository.findById(view.registrationRequestId()).orElse(null);
        LocalDateTime acceptedAt = registration == null ? null : registration.getTermsAcceptedAt();
        return new TermsDto(view.registrationRequestId(), view.termsVersion(), view.preContract(), acceptedAt != null,
                acceptedAt, view.policy());
    }
}
