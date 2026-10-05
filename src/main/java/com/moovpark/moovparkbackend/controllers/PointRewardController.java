package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointRewardJob;
import com.moovpark.moovparkbackend.services.points.PointRewardService;
import com.moovpark.moovparkbackend.services.points.PointRewardService.RewardsView;
import com.moovpark.moovparkbackend.services.points.PointRewardService.SaveRuleRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13). Xem: chủ root + kế toán gắn root; sửa: chủ root — service
 * chặn tiếp ({@code PointRewardService}).
 */
@RestController
@RequestMapping("/api/partner/points/rewards")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','ACCOUNTANT')")
@Tag(name = "Partner - Points rewards", description = "Learning rewards: rules, budget, recent grants")
public class PointRewardController {

    private final CallerContextService callerContextService;
    private final PointRewardService rewardService;
    private final PointRewardJob rewardJob;

    public record SettingsRequest(Integer monthlyBudgetPoints, Integer studentMonthlyCap) {}

    @Operation(summary = "Learning reward rules, monthly budget and the latest grants")
    @GetMapping
    public RewardsView view(@AuthenticationPrincipal User user) {
        return rewardService.view(callerContextService.resolve(user));
    }

    @Operation(summary = "Set the monthly reward budget and the per-student monthly cap (empty = no limit)")
    @PutMapping("/settings")
    public RewardsView saveSettings(@RequestBody SettingsRequest request, @AuthenticationPrincipal User user) {
        return rewardService.saveSettings(callerContextService.resolve(user),
                request.monthlyBudgetPoints(), request.studentMonthlyCap());
    }

    @Operation(summary = "Create a learning reward rule")
    @PostMapping("/rules")
    public RewardsView createRule(@RequestBody SaveRuleRequest request, @AuthenticationPrincipal User user) {
        return rewardService.saveRule(callerContextService.resolve(user), user.getId(), null, request);
    }

    @Operation(summary = "Update a learning reward rule (points, scope, on / off)")
    @PutMapping("/rules/{ruleId}")
    public RewardsView updateRule(@PathVariable Integer ruleId, @RequestBody SaveRuleRequest request,
                                  @AuthenticationPrincipal User user) {
        return rewardService.saveRule(callerContextService.resolve(user), user.getId(), ruleId, request);
    }

    /**
     * "Xét thưởng ngay": chạy luật đang bật của cây này luôn (không chờ job đêm). {@code month} = tháng xét đi học đủ
     * (yyyy-MM, mặc định tháng trước). Trả số lần theo kết quả: GRANTED, ALREADY_GRANTED, BUDGET_REACHED...
     */
    @Operation(summary = "Run learning rewards now for this tree (attendance month defaults to last month)")
    @PostMapping("/run")
    public java.util.Map<PointRewardService.GrantOutcome, Integer> runNow(
            @RequestParam(required = false) String month, @AuthenticationPrincipal User user) {
        var target = rewardService.requireRunNow(callerContextService.resolve(user),
                month != null && !month.isBlank() ? java.time.YearMonth.parse(month) : null);
        return rewardJob.runNowForRoot(target.rootId(), target.month());
    }
}
