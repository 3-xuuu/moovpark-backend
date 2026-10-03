package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.CounterTopupRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Quầy thu điểm (docs/WALLET_POINTS_PLAN.md §4.1, §5.2). W2: nạp tại quầy. W3 thêm quét QR và trừ
 * điểm vào cùng controller.
 *
 * <p>Cửa ngoài ở URL ({@code Endpoints.POINTS_POS_ROUTES}) mở cho chủ, lễ tân, kế toán; ai được nạp
 * (chủ tổ hợp, lễ tân và kế toán GẮN TỔ HỢP) do {@link PointTopupService#counterTopup} quyết.</p>
 */
@RestController
@RequestMapping("/api/partner/points/pos")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','PARTNER','RECEPTION','ACCOUNTANT')")
@Tag(name = "Partner - Points counter", description = "Points counter: top up at the desk")
public class PointCounterController {

    private final CallerContextService callerContextService;
    private final PointTopupService topupService;

    @Operation(summary = "Top up a parent / teacher wallet at the counter after collecting cash or a transfer")
    @PostMapping("/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public TopupView counterTopup(@Valid @RequestBody CounterTopupRequest request,
                                  @AuthenticationPrincipal User user) {
        return topupService.counterTopup(callerContextService.resolve(user), user.getId(), request);
    }
}
