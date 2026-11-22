package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.AdminBanner;
import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.PublicBanner;
import com.moovpark.moovparkbackend.dto.response.TalentBannerResponses.UpsertBanner;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentBanner;
import com.moovpark.moovparkbackend.models.TalentBanner.LinkType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentBannerRepository;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Banner quảng cáo tuyển dụng ở hero talent.moovpark.com. Admin MoovPark tạo, sửa, bật / tắt; khách chỉ đọc banner đang chạy.
 *
 * WHY kiểm đích ở cả lúc lưu lẫn lúc đọc: lúc lưu chặn gõ sai slug; lúc đọc bỏ banner trỏ tới tin đã đóng / bị gỡ, để
 * khách không bấm vào quảng cáo rồi gặp trang 404 (tin hết hạn sau khi banner đã lên).
 * WHY chỉ nhận URL ngoài dạng https: banner là chỗ dễ bị lợi dụng để dẫn khách tới trang lừa đảo; https + host bắt buộc
 * chặn được javascript:, data: và link không mã hoá.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TalentBannerService {

    /** Số banner tối đa trả cho hero, đủ xoay vòng mà không tải cả kho. */
    static final int PUBLIC_LIMIT = 10;
    private static final long IMAGE_MAX_BYTES = 3L * 1024 * 1024;
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final TalentBannerRepository banners;
    private final JobPostRepository jobPosts;
    private final PartnerRepository partners;
    private final FileService files;

    @Transactional(readOnly = true)
    public List<PublicBanner> live() {
        List<TalentBanner> rows = banners.findLive(LocalDateTime.now());
        Set<String> publishedJobs = publishedJobSlugs(rows);
        return rows.stream()
                .filter(b -> b.getLinkType() != LinkType.JOB || publishedJobs.contains(b.getLinkTarget()))
                .limit(PUBLIC_LIMIT)
                .map(b -> new PublicBanner(b.getId(), b.getTitle(), b.getImageUrl(), href(b), b.getLinkType() == LinkType.EXTERNAL))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminBanner> list() {
        List<TalentBanner> rows = banners.findAllByOrderBySortOrderAscIdDesc();
        Set<String> publishedJobs = publishedJobSlugs(rows);
        Map<Integer, String> advertiserNames = partners.findAllById(rows.stream()
                        .map(TalentBanner::getAdvertiserPartnerId).filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName, (a, b) -> a));
        LocalDateTime now = LocalDateTime.now();
        return rows.stream().map(b -> toAdmin(b, advertiserNames.get(b.getAdvertiserPartnerId()),
                b.isLiveAt(now) && (b.getLinkType() != LinkType.JOB || publishedJobs.contains(b.getLinkTarget())))).toList();
    }

    /** Ảnh 4:3 cho cột phải hero. Chỉ JPG / PNG / WebP (FileService chung còn nhận cả video). */
    public String uploadImage(MultipartFile file) {
        if (file == null || file.getContentType() == null || !IMAGE_TYPES.contains(file.getContentType())) {
            throw new BusinessException("Upload the banner as a JPG, PNG or WebP image.");
        }
        return files.saveImageFile(file, "talent-banners", IMAGE_MAX_BYTES);
    }

    @Transactional
    public AdminBanner create(UpsertBanner body, Integer adminId) {
        TalentBanner banner = TalentBanner.builder().createdByUserId(adminId).build();
        apply(banner, body);
        TalentBanner saved = banners.save(banner);
        log.info("Talent banner created: id={}, by={}", saved.getId(), adminId);
        return toAdmin(saved);
    }

    @Transactional
    public AdminBanner update(Integer id, UpsertBanner body) {
        TalentBanner banner = find(id);
        String previousImage = banner.getImageUrl();
        apply(banner, body);
        TalentBanner saved = banners.save(banner);
        if (!Objects.equals(previousImage, saved.getImageUrl())) files.deleteFile(previousImage);
        return toAdmin(saved);
    }

    @Transactional
    public AdminBanner setActive(Integer id, boolean active) {
        TalentBanner banner = find(id);
        banner.setActive(active);
        return toAdmin(banners.save(banner));
    }

    @Transactional
    public void delete(Integer id) {
        TalentBanner banner = find(id);
        banners.delete(banner);
        files.deleteFile(banner.getImageUrl());
        log.info("Talent banner deleted: id={}", id);
    }

    private TalentBanner find(Integer id) {
        return banners.findById(id).orElseThrow(() -> new ResourceNotFoundException("Banner not found."));
    }

    private void apply(TalentBanner banner, UpsertBanner body) {
        String target = body.linkTarget().trim();
        switch (body.linkType()) {
            case JOB -> {
                if (jobPosts.findBySlugAndStatus(target, JobPostStatus.PUBLISHED).isEmpty()) {
                    throw new BusinessException("No published job with this slug.");
                }
            }
            case CENTER -> {
                if (!partners.existsBySlug(target)) throw new BusinessException("No center with this slug.");
            }
            case EXTERNAL -> target = requireHttpsUrl(target);
        }
        if (body.startsAt() != null && body.endsAt() != null && !body.endsAt().isAfter(body.startsAt())) {
            throw new BusinessException("The end time must be after the start time.");
        }
        if (body.advertiserPartnerId() != null && !partners.existsById(body.advertiserPartnerId())) {
            throw new BusinessException("Advertiser not found.");
        }
        banner.setTitle(body.title().trim());
        banner.setImageUrl(body.imageUrl().trim());
        banner.setLinkType(body.linkType());
        banner.setLinkTarget(target);
        banner.setAdvertiserPartnerId(body.advertiserPartnerId());
        banner.setStartsAt(body.startsAt());
        banner.setEndsAt(body.endsAt());
        banner.setSortOrder(body.sortOrder() == null ? 0 : body.sortOrder());
        banner.setActive(body.active() == null || body.active());
    }

    static String requireHttpsUrl(String raw) {
        try {
            URI uri = new URI(raw);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BusinessException("External links must be full https:// URLs.");
            }
            return uri.toString();
        } catch (URISyntaxException e) {
            throw new BusinessException("External links must be full https:// URLs.");
        }
    }

    private static String href(TalentBanner b) {
        return switch (b.getLinkType()) {
            case JOB -> "/jobs/" + b.getLinkTarget();
            case CENTER -> "/centers/" + b.getLinkTarget();
            case EXTERNAL -> b.getLinkTarget();
        };
    }

    private Set<String> publishedJobSlugs(List<TalentBanner> rows) {
        Set<String> slugs = rows.stream().filter(b -> b.getLinkType() == LinkType.JOB)
                .map(TalentBanner::getLinkTarget).collect(Collectors.toSet());
        if (slugs.isEmpty()) return Set.of();
        return jobPosts.findBySlugInAndStatus(slugs, JobPostStatus.PUBLISHED).stream()
                .map(JobPost::getSlug).collect(Collectors.toSet());
    }

    private AdminBanner toAdmin(TalentBanner b) {
        String advertiser = b.getAdvertiserPartnerId() == null ? null
                : partners.findById(b.getAdvertiserPartnerId()).map(Partner::getName).orElse(null);
        boolean live = b.isLiveAt(LocalDateTime.now()) && (b.getLinkType() != LinkType.JOB
                || jobPosts.findBySlugAndStatus(b.getLinkTarget(), JobPostStatus.PUBLISHED).isPresent());
        return toAdmin(b, advertiser, live);
    }

    private static AdminBanner toAdmin(TalentBanner b, String advertiserName, boolean live) {
        return new AdminBanner(b.getId(), b.getTitle(), b.getImageUrl(), b.getLinkType(), b.getLinkTarget(),
                b.getAdvertiserPartnerId(), advertiserName, b.getStartsAt(), b.getEndsAt(),
                b.getSortOrder() == null ? 0 : b.getSortOrder(), Boolean.TRUE.equals(b.getActive()), live, b.getCreatedAt());
    }
}
