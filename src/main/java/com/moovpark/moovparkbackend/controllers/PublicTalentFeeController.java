package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Mức phí Talent mặc định cho trang giới thiệu trên talent.moovpark.com, để không ghi cứng số trên trang. */
@RestController
@RequestMapping("/api/public/talent/fee-rate")
@RequiredArgsConstructor
@Tag(name = "Public Talent fee", description = "Mức phí Talent mặc định")
public class PublicTalentFeeController {

    private final TalentFeeRateService feeRates;
    private final TalentWalletPolicy policy;

    /** walletEnabled = false khi ví chưa mở (chờ luật sư): trang không nhắc tới việc trừ từ số dư. */
    public record FeeRateView(int defaultFeePoints, boolean walletEnabled, Prices prices) {}

    /** Giá Lite theo Moov Points cho bảng giá công khai trên trang "Dành cho trung tâm". */
    public record Prices(int freeActivePosts, long extraPostCredits, long boost7dCredits, long unlockContactCredits, long homeSlot7dCredits, long bumpCredits) {}

    @Operation(summary = "Mức phí Talent mặc định (Point mỗi buổi dạy)")
    @GetMapping
    public ResponseEntity<FeeRateView> get() {
        return ResponseEntity.ok(new FeeRateView(feeRates.defaultRate(), policy.isEnabled(),
                new Prices(JobPostService.LITE_FREE_ACTIVE_POSTS, policy.priceExtraPostCredits(), policy.priceBoost7dCredits(), policy.priceUnlockContactCredits(), policy.priceHomeSlot7dCredits(), policy.priceBumpCredits())));
    }
}
