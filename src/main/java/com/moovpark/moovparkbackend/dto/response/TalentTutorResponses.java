package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * DTO của hồ sơ gia sư công khai (/tutors) và của luồng mở liên hệ / mời ứng tuyển.
 *
 * <p>Cố ý KHÔNG có: email, SĐT, CV, toạ độ, id nội bộ, file chứng chỉ. Thêm trường vào các record công khai ở đây là thêm
 * dữ liệu cá nhân ra internet: phải có test ở TalentPublicTutorsIT.</p>
 */
public final class TalentTutorResponses {

    private TalentTutorResponses() {}

    public record TutorCard(String slug, String displayName, String headline, Integer yearsExp, String province, String country,
                            boolean online, List<String> subjects, List<String> gradeLevels,
                            boolean identityVerified, int verifiedCertificateCount) {}

    /** Chỉ chứng chỉ admin đã xác minh, chỉ tên: file chứng chỉ không bao giờ ra công khai. */
    public record TutorCertificate(String name) {}

    public record TutorDetail(String slug, String displayName, String headline, String bio, Integer yearsExp,
                              String province, String country, boolean online, Integer radiusKm,
                              List<String> subjects, List<String> gradeLevels, List<String> availability,
                              List<TutorCertificate> certificates, String videoUrl, boolean identityVerified) {}

    public record TutorPage(List<TutorCard> items, long totalElements, int totalPages, int page, int size) {}

    public record ContactView(String phone, String email) {}

    /**
     * Trạng thái của MỘT gia sư với tổ chức đang đăng nhập. {@code contact} chỉ có khi đã mở (đã trả, hoặc gia sư đã ứng tuyển).
     * {@code applied}: gia sư đã tự ứng tuyển vào tin của tổ chức nên mở miễn phí.
     */
    public record ContactStatus(boolean unlocked, boolean applied, boolean walletEnabled, boolean liteRules,
                                long priceCredits, ContactView contact) {}

    public record InviteResult(boolean alreadyInvited) {}
}
