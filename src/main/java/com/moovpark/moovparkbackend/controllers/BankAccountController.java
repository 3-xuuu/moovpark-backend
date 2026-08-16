package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SaveBankAccountRequest;
import com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail;
import com.moovpark.moovparkbackend.dto.response.VnBankResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.VnBankDirectoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/partner/bank-accounts")
@RequiredArgsConstructor
@Tag(name = "Partner - Bank Accounts", description = "Bank account CRUD (stored as JSONB)")
public class BankAccountController {

    private final BankAccountService bankService;
    private final PartnerService partnerService;
    private final VnBankDirectoryService vnBankDirectoryService;

    @Operation(summary = "List all bank accounts")
    @GetMapping
    public ResponseEntity<List<BankAccountDetail>> listBankAccounts(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(bankService.listBankAccounts(getPartnerId(user)));
    }

    @Operation(summary = "Danh sách ngân hàng VN hỗ trợ VietQR — cho dropdown FE lấy đúng BIN")
    @GetMapping("/vn-banks")
    public ResponseEntity<List<VnBankResponse>> listVnBanks() {
        return ResponseEntity.ok(vnBankDirectoryService.listBanks());
    }

    @Operation(summary = "List active bank accounts for payment selection (root-resolved)")
    @GetMapping("/for-payment")
    public ResponseEntity<List<BankAccountDetail>> listForPayment(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(bankService.listActiveForPayment(getPartnerId(user)));
    }

    @Operation(summary = "Get bank account by index")
    @GetMapping("/{index}")
    public ResponseEntity<BankAccountDetail> getBankAccount(
            @PathVariable int index,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(bankService.getBankAccount(getPartnerId(user), index));
    }

    @Operation(summary = "Save (create/update) bank account with optional QR image upload")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> saveBankAccount(
            @Valid @RequestPart("bank") SaveBankAccountRequest request,
            @RequestPart(value = "qrImage", required = false) MultipartFile qrImage,
            @AuthenticationPrincipal User user) {
        bankService.saveBankAccount(request, qrImage, getPartnerId(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Delete bank account by index (with QR image cleanup)")
    @DeleteMapping("/{index}")
    public ResponseEntity<Void> deleteBankAccount(
            @PathVariable int index,
            @AuthenticationPrincipal User user) {
        bankService.deleteBankAccount(getPartnerId(user), index);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Root lists pending branch bank-account changes")
    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<List<com.moovpark.moovparkbackend.dto.response.BankAccountResponses.PendingBankAccountChange>> pending(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(bankService.listPendingChanges(getPartnerId(user)));
    }

    @PostMapping("/pending/{branchId}/approve")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> approve(@PathVariable Integer branchId, @AuthenticationPrincipal User user) {
        bankService.approvePendingChange(getPartnerId(user), branchId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/pending/{branchId}/reject")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> reject(@PathVariable Integer branchId, @AuthenticationPrincipal User user) {
        bankService.rejectPendingChange(getPartnerId(user), branchId);
        return ResponseEntity.noContent().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
