package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.TalentBanner;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** DTO của banner quảng cáo Talent (V187): bản công khai cho hero và bản đầy đủ cho trang admin. */
public final class TalentBannerResponses {

    private TalentBannerResponses() {}

    /**
     * Banner hiện ở hero. {@code href} đã dựng sẵn: đường dẫn trong talent ("/jobs/…", "/centers/…") hoặc URL ngoài
     * ({@code external = true}, FE mở tab mới). {@code imageUrl} là đường dẫn lưu trữ, FE ghép qua getFileUrl.
     */
    public record PublicBanner(Integer id, String title, String imageUrl, String href, boolean external) {}

    public record AdminBanner(
            Integer id,
            String title,
            String imageUrl,
            TalentBanner.LinkType linkType,
            String linkTarget,
            Integer advertiserPartnerId,
            String advertiserName,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            int sortOrder,
            boolean active,
            /** Đang hiện công khai ngay lúc này (bật + trong khung giờ + đích còn hợp lệ). */
            boolean live,
            LocalDateTime createdAt
    ) {}

    /** Tạo / sửa banner. Ảnh tải lên trước qua POST /api/admin/talent/banners/image rồi gửi đường dẫn vào đây. */
    public record UpsertBanner(
            @NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 500) String imageUrl,
            @NotNull TalentBanner.LinkType linkType,
            @NotBlank @Size(max = 500) String linkTarget,
            Integer advertiserPartnerId,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            @Min(0) @Max(9999) Integer sortOrder,
            Boolean active
    ) {}

    public record UploadedImage(String imageUrl) {}
}
