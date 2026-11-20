package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Nguồn nhẹ cho sitemap.xml của talent.moovpark.com (/tutors, /classes). Chỉ slug công khai và mốc cập nhật: không có tên,
 * liên hệ hay bất kỳ trường nào khác của gia sư / phụ huynh. Thêm trường vào đây là thêm dữ liệu ra internet.
 */
public final class TalentSitemapResponses {

    private TalentSitemapResponses() {}

    /** {@code lastModified} giờ máy chủ (LocalDateTime trần, như các DTO công khai khác); có thể null. */
    public record SitemapEntry(String slug, LocalDateTime lastModified) {}
}
