package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.TopUpSessionsRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/partner/moovpass-keys")
@RequiredArgsConstructor
@Tag(name = "Partner - MoovPass Keys", description = "MoovPass key generation and management")
public class MoovPassKeyController {

    private final MoovPassKeyService keyService;
    private final PartnerService partnerService;
    private final FinanceSettingsService financeSettingsService;

    @Operation(summary = "List all keys (center-aware) — legacy, tra toan bo. Web dung /search.")
    @GetMapping
    public ResponseEntity<List<KeySummary>> listKeys(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.listKeys(getPartnerId(user)));
    }

    @Operation(summary = "Paginated + filtered keys (center-aware) — server-side cho data lon")
    @GetMapping("/search")
    public ResponseEntity<Page<KeySummary>> searchKeys(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category) {
        // ORDER BY nam trong query native → Pageable chi can offset/limit (unsorted).
        var pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 200)));
        return ResponseEntity.ok(
                keyService.searchKeys(getPartnerId(user), search, status, category, pageable));
    }

    @Operation(summary = "KPI counts cho card thong ke MoovPass (toan scope)")
    @GetMapping("/stats")
    public ResponseEntity<KeyStats> keyStats(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.getKeyStats(getPartnerId(user)));
    }

    @Operation(summary = "Get form data for key generation (users + classes dropdowns)")
    @GetMapping("/generate-form")
    public ResponseEntity<GenerateFormData> getGenerateForm(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.getGenerateFormData(getPartnerId(user)));
    }

    @Operation(summary = "Generate MoovPass keys (batch for EntryPass, single for ClassPass)")
    @PostMapping("/generate")
    public ResponseEntity<GenerateResult> generateKeys(
            @Valid @RequestBody GenerateMoovPassRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(keyService.generateKeys(request, getPartnerId(user)));
    }

    @Operation(summary = "Get single key print data (with QR code)")
    @GetMapping("/print/{id}")
    public ResponseEntity<PrintKeyData> printKey(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(keyService.getPrintKey(id, getPartnerId(user)));
    }

    @Operation(summary = "Get batch key print data")
    @GetMapping("/print")
    public ResponseEntity<List<PrintKeyData>> printKeys(
            @RequestParam String ids,
            @AuthenticationPrincipal User user) {
        var idList = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .toList();
        return ResponseEntity.ok(keyService.getPrintKeys(idList, getPartnerId(user)));
    }

    @Operation(summary = "Top-up sessions into an existing Session Pass (cộng buổi vào thẻ cũ)")
    @PostMapping("/{id}/top-up")
    public ResponseEntity<Void> topUpSessions(
            @PathVariable Integer id,
            @Valid @RequestBody TopUpSessionsRequest request,
            @AuthenticationPrincipal User user) {
        // Đợt B: chỉ guard khi có thu tiền — cộng buổi miễn phí không phải xác nhận thanh toán.
        if (request.amount() != null && request.amount().signum() > 0) {
            financeSettingsService.assertCanConfirmPayments(user);
        }
        keyService.topUpSessions(id, request, getPartnerId(user), user.getId());
        return ResponseEntity.noContent().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}

