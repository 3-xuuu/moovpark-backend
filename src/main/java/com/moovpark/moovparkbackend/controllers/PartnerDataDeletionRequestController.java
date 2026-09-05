package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.DataDeletionRequestRequests.ResolveRequest;
import com.moovpark.moovparkbackend.dto.response.DataDeletionRequestResponses.Item;
import com.moovpark.moovparkbackend.dto.response.DataDeletionRequestResponses.ItemPage;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * PartnerDataDeletionRequestController — CENTER/COMPLEX/PARTNER tự xử lý hàng
 * đợi "Right to be Forgotten" của tenant mình. Duyệt = ẩn danh hoá học sinh
 * NGAY (xem DataDeletionRequestServiceImpl.approveAndAnonymize) — hành động
 * không thể hoàn tác, FE nên xác nhận rõ trước khi gọi.
 *
 * <b>Auth scope:</b> luôn scope theo rootPartnerId của caller (mirror
 * PartnerAuditLogController) — không nhận rootPartnerId qua query param.
 */
@RestController
@RequestMapping("/api/partner/data-deletion-requests")
@RequiredArgsConstructor
@Tag(name = "Partner - Data Deletion Requests", description = "Right to be Forgotten — hàng đợi của tenant caller")
public class PartnerDataDeletionRequestController {

    private final DataDeletionRequestService requestService;
    private final PartnerService partnerService;
    private final PartnerRepository partnerRepository;

    @Operation(summary = "List yêu cầu xoá dữ liệu của tenant caller, lọc theo status nếu truyền vào")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ItemPage> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        Integer rootTenantId = resolveRootTenantId(user);

        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<DataDeletionRequest> pageResult = requestService.listForTenant(rootTenantId, status, pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();
        return ResponseEntity.ok(new ItemPage(
                items, safePage, safeSize, pageResult.getTotalElements(), pageResult.getTotalPages()));
    }

    @Operation(summary = "Duyệt — ẩn danh hoá học sinh NGAY, không thể hoàn tác")
    @PostMapping("/{id}/approve")
    public ResponseEntity<Item> approve(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody(required = false) ResolveRequest body
    ) {
        Integer rootTenantId = resolveRootTenantId(user);
        String note = body != null ? body.note() : null;
        DataDeletionRequest resolved = requestService.approveAndAnonymize(id, rootTenantId, user.getId(), note);
        return ResponseEntity.ok(toItem(resolved));
    }

    @Operation(summary = "Từ chối — không đụng dữ liệu học sinh")
    @PostMapping("/{id}/reject")
    public ResponseEntity<Item> reject(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody(required = false) ResolveRequest body
    ) {
        Integer rootTenantId = resolveRootTenantId(user);
        String note = body != null ? body.note() : null;
        DataDeletionRequest resolved = requestService.reject(id, rootTenantId, user.getId(), note);
        return ResponseEntity.ok(toItem(resolved));
    }

    /** Zone con → resolve lên Center/Complex gốc, mirror PlanQuotaValidator/TrialReadOnlyFilter. */
    private Integer resolveRootTenantId(User user) {
        Integer callerPartnerId = partnerService.findByUserId(user.getId()).id();
        Partner caller = partnerRepository.findById(callerPartnerId).orElseThrow();
        return caller.getParentId() != null ? caller.getParentId() : caller.getId();
    }

    private Item toItem(DataDeletionRequest r) {
        return new Item(
                r.getId(), r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getRequestedByParentId(),
                r.getRequestedByParent() != null ? r.getRequestedByParent().getFullName() : null,
                r.getReason(), r.getStatus().name(),
                r.getCreatedAt(), r.getResolvedAt(), r.getResolvedByUserId(), r.getResolutionNote());
    }
}
