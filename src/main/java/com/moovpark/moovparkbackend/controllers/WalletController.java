package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.WalletRequests.*;
import com.moovpark.moovparkbackend.dto.response.WalletResponses.*;
import com.moovpark.moovparkbackend.services.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/partners/{partnerId}/wallet")
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Partner wallet & transaction management")
public class WalletController {

    private final WalletService walletService;

    @Operation(summary = "Get or create partner wallet")
    @GetMapping
    public ResponseEntity<WalletSummary> getWallet(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(walletService.getOrCreate(partnerId));
    }

    // [D] Đọc ví (GET) mở cho parent (family-web). Thao tác tiền chỉ admin tenant.
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Deposit to partner wallet")
    @PostMapping("/deposits")
    public ResponseEntity<WalletSummary> deposit(
            @PathVariable Integer partnerId,
            @Valid @RequestBody DepositRequest request) {
        return ResponseEntity.ok(
                walletService.deposit(partnerId, request.amount(), request.description(), request.referenceId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Withdraw from partner wallet")
    @PostMapping("/withdrawals")
    public ResponseEntity<WalletSummary> withdraw(
            @PathVariable Integer partnerId,
            @Valid @RequestBody WithdrawRequest request) {
        return ResponseEntity.ok(
                walletService.withdraw(partnerId, request.amount(), request.description(), request.referenceId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Transfer between partner wallets")
    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(
            @PathVariable Integer partnerId,
            @Valid @RequestBody TransferRequest request) {
        walletService.transfer(partnerId, request.recipientPartnerId(), request.amount(), request.description());
    }

    @Operation(summary = "Get paginated wallet transactions")
    @GetMapping("/transactions")
    public ResponseEntity<Page<TransactionSummary>> getTransactions(
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(walletService.getTransactions(partnerId, filter, type, page, size));
    }

    @Operation(summary = "Get wallet statistics")
    @GetMapping("/statistics")
    public ResponseEntity<WalletStatistics> getWalletStatistics(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(walletService.getStatistics(partnerId));
    }
}
