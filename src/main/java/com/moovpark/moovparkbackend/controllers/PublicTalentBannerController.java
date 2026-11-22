package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.PublicBanner;
import com.moovpark.moovparkbackend.services.talent.TalentBannerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/** Banner quảng cáo đang chạy cho hero talent.moovpark.com. Công khai, chỉ đọc. */
@RestController
@RequiredArgsConstructor
@Tag(name = "Public Talent Banners", description = "Banner quảng cáo tuyển dụng ở trang chủ talent")
public class PublicTalentBannerController {

    private final TalentBannerService service;

    /** Cache ngắn 60 giây: trang chủ được tải nhiều, banner đổi theo giờ chứ không theo giây. */
    @GetMapping("/api/public/talent/banners")
    public ResponseEntity<List<PublicBanner>> live() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic()).body(service.live());
    }
}
