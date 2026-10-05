package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointCampaignService;
import com.moovpark.moovparkbackend.services.points.PointCampaignService.CampaignView;
import com.moovpark.moovparkbackend.services.points.PointCampaignService.SaveCampaignRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Chiến dịch thưởng khi nạp (W6, docs/WALLET_POINTS_PLAN.md §7.14). Xem: chủ + kế toán gắn root; sửa: chủ. */
@RestController
@RequestMapping("/api/partner/points/campaigns")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','ACCOUNTANT')")
@Tag(name = "Partner - Points campaigns", description = "Time-boxed top-up bonus campaigns")
public class PointCampaignController {

    private final CallerContextService callerContextService;
    private final PointCampaignService campaignService;

    @Operation(summary = "Top-up bonus campaigns (times in the venue's time zone)")
    @GetMapping
    public List<CampaignView> list(@AuthenticationPrincipal User user) {
        return campaignService.list(callerContextService.resolve(user));
    }

    @Operation(summary = "Create a top-up bonus campaign")
    @PostMapping
    public List<CampaignView> create(@RequestBody SaveCampaignRequest request, @AuthenticationPrincipal User user) {
        return campaignService.save(callerContextService.resolve(user), user.getId(), null, request);
    }

    @Operation(summary = "Update a top-up bonus campaign (also turns it on / off)")
    @PutMapping("/{id}")
    public List<CampaignView> update(@PathVariable Integer id, @RequestBody SaveCampaignRequest request,
                                     @AuthenticationPrincipal User user) {
        return campaignService.save(callerContextService.resolve(user), user.getId(), id, request);
    }
}
