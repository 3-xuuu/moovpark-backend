package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.SchoolContextResponses.BranchSummary;
import com.moovpark.moovparkbackend.dto.response.SchoolContextResponses.SchoolContext;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Ngữ cảnh tenant cho school-web.
 *
 * <p>WHY tồn tại: JWT/AuthProfile không mang {@code parentId}, nên FE không thể
 * biết tài khoản đang ở trung tâm hay chi nhánh — mà đó chính là thứ quyết định
 * shell nào được render và endpoint nào gọi được.</p>
 */
@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
@Tag(name = "School Context", description = "Ngữ cảnh tenant cho school-web")
public class SchoolContextController {

    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;

    @Operation(summary = "[STAFF] Tôi là ai, ở cấp nào của cây tenant")
    @GetMapping("/me/context")
    public ResponseEntity<SchoolContext> me(@AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return ResponseEntity.ok(SchoolContext.builder()
                .userId(user.getId())
                .partnerId(ctx.partnerId())
                .partnerName(ctx.partnerName())
                .rootId(ctx.rootId())
                .rootName(ctx.rootName())
                .isRootNode(ctx.isRootNode())
                .isOwner(ctx.isOwner())
                .staffId(ctx.staffId())
                .role(ctx.role() != null ? ctx.role().name() : null)
                .currencyCode(com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(
                        partnerRepository.findById(ctx.rootId())
                                .map(com.moovpark.moovparkbackend.models.Partner::getCountry)
                                .orElse(null)))
                .build());
    }

    /**
     * Chi nhánh con của node caller. Chi nhánh không có con → trả rỗng, nên client
     * không cần biết trước mình ở cấp nào để gọi.
     */
    @Operation(summary = "[STAFF] Danh sách chi nhánh trong phạm vi")
    @GetMapping("/branches")
    public ResponseEntity<List<BranchSummary>> branches(@AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        List<BranchSummary> rows = partnerRepository.findByParentId(ctx.partnerId())
                .stream()
                .map(p -> BranchSummary.builder().id(p.getId()).name(p.getName()).build())
                .toList();
        return ResponseEntity.ok(rows);
    }
}
