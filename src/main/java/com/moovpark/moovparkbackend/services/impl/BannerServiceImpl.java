package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.BannerResponses.BannerResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Banner;
import com.moovpark.moovparkbackend.repositories.BannerRepository;
import com.moovpark.moovparkbackend.services.BannerService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BannerServiceImpl implements BannerService {

    private static final long MAX_BANNER_SIZE = 10 * 1024 * 1024; // 10MB
    private static final int MAX_ACTIVE_BANNERS = 3;

    private final BannerRepository bannerRepository;
    private final FileService fileService;
    private final PlanQuotaValidator quotaValidator;

    @Override
    @Transactional(readOnly = true)
    public List<BannerResponse> getBanners(Integer partnerId) {
        return bannerRepository.findByPartnerId(partnerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BannerResponse getBanner(Integer id, Integer partnerId) {
        return toResponse(findOrThrow(id, partnerId));
    }

    @Override
    @Transactional
    public BannerResponse saveBanner(Integer partnerId, MultipartFile imageFile, String link) {
        // Feature gate (plan_limits): Trial khong duoc tao banner marketing.
        // Gate truoc khi upload file → tranh ghi file rac roi moi reject.
        quotaValidator.assertFeatureAllowed(PlanFeature.BANNERS, partnerId);

        String imageUrl = fileService.saveImageFile(imageFile, "banners", MAX_BANNER_SIZE);

        Banner banner = Banner.builder()
                .partnerId(partnerId)
                .image(imageUrl)
                .link(link)
                .isActive(false)
                .build();

        return toResponse(bannerRepository.save(banner));
    }

    @Override
    @Transactional
    public BannerResponse toggleActive(Integer id, Integer partnerId) {
        Banner banner = findOrThrow(id, partnerId);

        if (!banner.isActive()) {
            // Feature gate: Trial không được BẬT banner (kể cả banner cũ) — đồng bộ saveBanner.
            // Chỉ gate chiều bật; cho phép TẮT khi gói hết quyền để gỡ banner xuống, tránh kẹt dữ liệu.
            quotaValidator.assertFeatureAllowed(PlanFeature.BANNERS, partnerId);

            // WHY: .NET business rule — max 3 active banners per partner.
            long activeCount = bannerRepository.countByPartnerIdAndIsActiveTrue(partnerId);
            if (activeCount >= MAX_ACTIVE_BANNERS) {
                throw new BusinessException(
                        "Maximum " + MAX_ACTIVE_BANNERS + " active banners allowed per partner");
            }
        }

        banner.setActive(!banner.isActive());
        return toResponse(bannerRepository.save(banner));
    }

    @Override
    @Transactional
    public void deleteBanner(Integer id, Integer partnerId) {
        Banner banner = findOrThrow(id, partnerId);
        fileService.deleteFile(banner.getImage());
        bannerRepository.delete(banner);
    }

    private Banner findOrThrow(Integer id, Integer partnerId) {
        return bannerRepository.findByIdAndPartnerId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Banner not found for ID: " + id));
    }

    private BannerResponse toResponse(Banner b) {
        return new BannerResponse(b.getId(), b.getPartnerId(), b.getImage(), b.getLink(), b.isActive(), b.getCreatedAt());
    }
}
