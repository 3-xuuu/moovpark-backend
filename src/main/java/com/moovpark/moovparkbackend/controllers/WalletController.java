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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.CallerContextService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Set;

@RestController
@RequestMapping("/api/partners/{partnerId}/wallet")
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Partner wallet & transaction management")
public class WalletController {

    private final WalletService walletService;
    private final CallerContextService callerContextService;

    private static final Set<UserRole> OWNER_ROLES = Set.of(UserRole.CENTER, UserRole.COMPLEX, UserRole.PARTNER);

    @Operation(summary = "Get or create partner wallet")
    @GetMapping
    public ResponseEntity<WalletSummary> getWallet(@PathVariable Integer partnerId,
                                                   @AuthenticationPrincipal User user) {
        if (isAppUser(user)) {
            return ResponseEntity.ok(new WalletSummary(
                    null, partnerId, null, null, null, BigDecimal.ZERO, BigDecimal.ZERO, "VND", null));
        }
        assertWalletReadable(user, partnerId);
        return ResponseEntity.ok(walletService.getOrCreate(partnerId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Deposit to partner wallet")
    @PostMapping("/deposits")
    public ResponseEntity<WalletSummary> deposit(
            @PathVariable Integer partnerId,
            @Valid @RequestBody DepositRequest request,
            @AuthenticationPrincipal User user) {
        assertWalletWritable(user, partnerId);
        return ResponseEntity.ok(
                walletService.deposit(partnerId, request.amount(), request.description(), request.referenceId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Withdraw from partner wallet")
    @PostMapping("/withdrawals")
    public ResponseEntity<WalletSummary> withdraw(
            @PathVariable Integer partnerId,
            @Valid @RequestBody WithdrawRequest request,
            @AuthenticationPrincipal User user) {
        assertWalletWritable(user, partnerId);
        return ResponseEntity.ok(
                walletService.withdraw(partnerId, request.amount(), request.description(), request.referenceId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "Transfer between partner wallets")
    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(
            @PathVariable Integer partnerId,
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal User user) {
        assertWalletWritable(user, partnerId);
        walletService.transfer(partnerId, request.recipientPartnerId(), request.amount(), request.description());
    }

    @Operation(summary = "Get paginated wallet transactions")
    @GetMapping("/transactions")
    public ResponseEntity<Page<TransactionSummary>> getTransactions(
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        if (isAppUser(user)) {
            return ResponseEntity.ok(Page.empty());
        }
        assertWalletReadable(user, partnerId);
        return ResponseEntity.ok(walletService.getTransactions(partnerId, filter, type, page, size));
    }

    @Operation(summary = "Get wallet statistics")
    @GetMapping("/statistics")
    public ResponseEntity<WalletStatistics> getWalletStatistics(
            @PathVariable Integer partnerId, @AuthenticationPrincipal User user) {
        if (isAppUser(user)) {
            return ResponseEntity.ok(new WalletStatistics(BigDecimal.ZERO, BigDecimal.ZERO, 0, 0));
        }
        assertWalletReadable(user, partnerId);
        return ResponseEntity.ok(walletService.getStatistics(partnerId));
    }

    /**
     * The legacy {@code wallets} row is the school's own wallet, not the parent's or teacher's.
     * Installed family / teacher apps still call these GETs, so they get an empty wallet instead
     * of a 403. Their real balance is the points wallet ({@code /api/app/points}).
     */
    private static boolean isAppUser(User user) {
        var roles = user.getRoles();
        return (roles.contains(UserRole.PARENT) || roles.contains(UserRole.TEACHER))
                && roles.stream().noneMatch(OWNER_ROLES::contains);
    }

    /** Reading the school's wallet is limited to the tenant admins who can also move its money. */
    private void assertWalletReadable(User user, Integer partnerId) {
        if (user.getRoles().stream().noneMatch(OWNER_ROLES::contains)) {
            throw new ForbiddenException("Only tenant admins can read the school wallet.");
        }
        assertWalletWritable(user, partnerId);
    }

    private void assertWalletWritable(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Wallet is outside your tenant scope.");
        }
    }
}
