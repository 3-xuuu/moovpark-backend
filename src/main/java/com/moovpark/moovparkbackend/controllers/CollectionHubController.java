package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivablePage;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.TransactionPage;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CollectionHubService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Hub "Thu tiền" — docs/COLLECTION_HUB_PLAN.md đợt C. Route: {@code Endpoints.COLLECTION_ROUTES}
 * (CENTER/COMPLEX/PARTNER/RECEPTION/ACCOUNTANT — cùng nhóm với hàng chờ chuyển khoản).
 *
 * <p>Scope: mặc định caller + zone con (root nhìn cả cây); truyền {@code partnerId} (zone
 * đang chọn ở header) để xem đúng 1 chi nhánh — kiểm tra ownsNode như PartnerInvoiceController.</p>
 */
@RestController
@RequestMapping("/api/partner/collection")
@RequiredArgsConstructor
@Tag(name = "Partner - Collection Hub", description = "Receivables and payment attempts")
public class CollectionHubController {

    private final CollectionHubService collectionHubService;
    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;

    @Operation(summary = "Khoản phải thu (tuition_charges) — status DRAFT|DUE|OVERDUE|PAID|CANCELLED|ALL")
    @GetMapping("/receivables")
    public ResponseEntity<ReceivablePage> receivables(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(collectionHubService.listReceivables(
                scope(user, partnerId), normalize(status), q, page, size));
    }

    @Operation(summary = "Giao dịch = link online + ảnh chuyển khoản — kind ONLINE|MANUAL, status PENDING|SUCCEEDED|FAILED|EXPIRED|CANCELLED|REJECTED")
    @GetMapping("/transactions")
    public ResponseEntity<TransactionPage> transactions(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(collectionHubService.listTransactions(
                scope(user, partnerId), normalize(kind), normalize(status), q, page, size));
    }

    private List<Integer> scope(User user, Integer partnerId) {
        CallerContext ctx = callerContextService.resolve(user);
        if (partnerId != null) {
            if (!callerContextService.ownsNode(ctx, partnerId)) {
                throw new ForbiddenException("Selected branch is outside your tenant scope.");
            }
            return List.of(partnerId);
        }
        List<Integer> ids = new ArrayList<>();
        ids.add(ctx.partnerId());
        ids.addAll(partnerRepository.findIdsByParentId(ctx.partnerId()));
        return ids;
    }

    /** "ALL"/rỗng → null (không lọc). */
    private static String normalize(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() || "ALL".equalsIgnoreCase(t) ? null : t;
    }
}
