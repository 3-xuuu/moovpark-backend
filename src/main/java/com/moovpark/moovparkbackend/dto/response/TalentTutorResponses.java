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

    /**
     * Trung tâm đang đăng hộ gia sư ("Đại diện bởi: ..."). Chỉ tên, slug trung tâm và huy hiệu: không có email hay SĐT của trung
     * tâm. Liên hệ gia sư đăng hộ đi qua form POST /api/public/talent/tutors/{slug}/contact-centre.
     */
    public record Representative(String name, String slug, boolean verified) {}

    public record TutorCard(String slug, String displayName, String headline, Integer yearsExp, String province, String country,
                            boolean online, List<String> subjects, List<String> gradeLevels,
                            boolean identityVerified, int verifiedCertificateCount, List<Representative> representedBy,
                            String avatarUrl) {}

    /** Chỉ chứng chỉ admin đã xác minh, chỉ tên: file chứng chỉ không bao giờ ra công khai. */
    public record TutorCertificate(String name) {}

    public record TutorDetail(String slug, String displayName, String headline, String bio, Integer yearsExp,
                              String province, String country, boolean online, Integer radiusKm,
                              List<String> subjects, List<String> gradeLevels, List<String> availability,
                              List<TutorCertificate> certificates, String videoUrl, boolean identityVerified,
                              List<Representative> representedBy, String avatarUrl) {}

    public record TutorPage(List<TutorCard> items, long totalElements, int totalPages, int page, int size) {}

    public record ContactView(String phone, String email) {}

    /**
     * Trạng thái của MỘT gia sư với tổ chức đang đăng nhập. {@code contact} chỉ có khi đã mở (đã trả, hoặc gia sư đã ứng tuyển).
     * {@code applied}: gia sư đã tự ứng tuyển vào tin của tổ chức nên mở miễn phí. {@code represented}: gia sư đang được một
     * trung tâm đăng hộ, nên không mở liên hệ trực tiếp (dùng form liên hệ qua trung tâm).
     */
    public record ContactStatus(boolean unlocked, boolean applied, boolean walletEnabled, boolean liteRules,
                                long priceCredits, ContactView contact, boolean represented) {}

    public record InviteResult(boolean alreadyInvited) {}

    /** Một lời mời đã gửi. slug null khi gia sư đã tắt công khai hoặc xoá hồ sơ (không còn trang để mở). */
    public record SentInvite(Integer id, String tutorName, String tutorSlug, Integer jobPostId, String jobTitle,
                             java.time.LocalDateTime invitedAt, boolean applied) {}
}
