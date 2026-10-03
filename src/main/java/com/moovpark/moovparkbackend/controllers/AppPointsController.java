package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.AppTopupRequest;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PackageView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.WalletView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import com.moovpark.moovparkbackend.services.points.PointTopupService.Owner;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Ví điểm trên app phụ huynh / giáo viên (docs/WALLET_POINTS_PLAN.md W2: xem ví, gói, nạp).
 *
 * <p><b>WHY không nhận parentId / teacherId như các API app khác:</b> chủ ví suy từ token
 * ({@code CallerContext}) — mỗi người chỉ có đúng một ví ở tổ hợp của mình, không có gì để chọn.
 * Chuyển khoản + ảnh đi qua luồng chung {@code /api/app/manual-payments} với
 * {@code sourceType=POINT_TOPUP}, {@code sourceRefId} = id lần nạp.</p>
 */
@RestController
@RequestMapping("/api/app/points")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('PARENT','TEACHER')")
@Tag(name = "App - Points", description = "Points wallet for parents and teachers: balance, packages, top-ups")
public class AppPointsController {

    private final CallerContextService callerContextService;
    private final PointTopupService topupService;

    @Operation(summary = "Caller's points wallet; available=false when the complex has no points program")
    @GetMapping("/wallet")
    public WalletView wallet(@AuthenticationPrincipal User user) {
        return topupService.wallet(owner(user));
    }

    @Operation(summary = "Active top-up packages of the caller's complex")
    @GetMapping("/packages")
    public List<PackageView> packages(@AuthenticationPrincipal User user) {
        return topupService.packages(owner(user));
    }

    @Operation(summary = "Caller's latest 50 top-ups")
    @GetMapping("/topups")
    public List<TopupView> topups(@AuthenticationPrincipal User user) {
        return topupService.listForOwner(owner(user));
    }

    @Operation(summary = "Start a top-up from a package (PENDING until paid)")
    @PostMapping("/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public TopupView createTopup(@Valid @RequestBody AppTopupRequest request, @AuthenticationPrincipal User user) {
        return topupService.createAppTopup(owner(user), request.packageId());
    }

    @Operation(summary = "Payment link on the complex's gateway for a PENDING top-up")
    @PostMapping("/topups/{topupId}/payment-intent")
    public PaymentIntentResponse createPaymentIntent(@PathVariable Integer topupId,
                                                     @AuthenticationPrincipal User user) {
        return topupService.createPaymentIntent(owner(user), topupId);
    }

    private Owner owner(User user) {
        return topupService.resolveOwner(callerContextService.resolve(user));
    }
}
