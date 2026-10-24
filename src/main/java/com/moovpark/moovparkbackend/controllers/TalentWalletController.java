package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Ví phí Talent của trung tâm gốc: xem số dư và sổ. Nạp tiền đi qua {@code POST /api/payments/checkout/talent-wallet}.
 * Cố ý không có endpoint hoàn / rút tiền.
 */
@RestController
@RequestMapping("/api/partner/talent-wallet")
@RequiredArgsConstructor
@Tag(name = "Center Credit Wallet", description = "Prepaid balance of a root center that pays the Talent fee")
public class TalentWalletController {

    private final TalentWalletService walletService;
    private final CallerContextService callerContextService;

    @Operation(summary = "Balance, currency and top-up limits of the Center Credit Wallet")
    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public TalentWalletService.Snapshot get(@AuthenticationPrincipal User user) {
        return walletService.snapshot(rootOf(user));
    }

    @Operation(summary = "Ledger of top-ups and per-session fees, newest first (cursor = id of the last row)")
    @GetMapping("/ledger")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public List<TalentWalletService.LedgerRow> ledger(@RequestParam(required = false) Integer before,
                                                      @RequestParam(defaultValue = "30") int limit,
                                                      @AuthenticationPrincipal User user) {
        return walletService.ledger(rootOf(user), before, limit);
    }

    /** Ví thuộc trung tâm gốc: chỉ chủ tài khoản ở node gốc được xem, chi nhánh và staff thì không. */
    private Integer rootOf(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner() || !ctx.isRootNode()) {
            throw new ForbiddenException("Only the center owner can manage the Center Credit Wallet.");
        }
        return ctx.rootId();
    }
}
