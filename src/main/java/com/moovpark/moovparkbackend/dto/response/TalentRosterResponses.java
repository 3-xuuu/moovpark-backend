package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO của trung tâm gia sư đăng hộ (docs/TALENT_PLAN.md Phase 2b).
 *
 * <p>Trung tâm chỉ thấy đúng những gì mình đã gõ (tên + email lúc mời) cùng trạng thái. Email, SĐT, CV, hồ sơ chi tiết của gia sư
 * KHÔNG nằm trong {@link RosterEntry}; trang đồng ý cho người cầm token ({@link ConsentView}) cũng không có dữ liệu hồ sơ ngoài
 * phần bản xem trước của hồ sơ do chính trung tâm tạo hộ. Thêm trường vào đây là thêm dữ liệu cá nhân ra ngoài: phải có test ở
 * TalentRosterIT.</p>
 */
public final class TalentRosterResponses {

    private TalentRosterResponses() {}

    /** @param slug chỉ có khi gia sư đang hiện công khai (đã đồng ý + đủ điều kiện hiển thị) */
    public record RosterEntry(Integer id, String status, String name, String email, boolean managedProfile,
                              boolean publiclyVisible, String slug, LocalDateTime invitedAt, LocalDateTime consentedAt,
                              LocalDateTime endedAt, LocalDateTime tokenExpiresAt, boolean canResend) {}

    public record RosterOverview(List<RosterEntry> entries, int used, int max, int invitesLeftToday) {}

    /** Phần xem trước hồ sơ đăng hộ sẽ công khai, chỉ cho hồ sơ do trung tâm tạo hộ (dữ liệu chính trung tâm đã gõ). */
    public record ManagedPreview(String displayName, String headline, String bio, List<String> subjects,
                                 List<String> gradeLevels, String province, List<String> availability, boolean online) {}

    /**
     * Trang đồng ý theo token: tên trung tâm, trạng thái, tên do trung tâm gõ. {@code canAccept}/{@code canDecline} khi đang mời;
     * {@code canWithdraw} khi đã đồng ý.
     */
    public record ConsentView(String status, String centreName, boolean centreVerified, String tutorName,
                              boolean managedProfile, ManagedPreview preview, String consentTextVersion,
                              LocalDateTime expiresAt, boolean canAccept, boolean canDecline, boolean canWithdraw) {}

    /** Một dòng trong mục "Trung tâm đại diện" của gia sư đăng nhập. */
    public record MyRosterItem(Integer id, String status, String centreName, boolean centreVerified, String centreSlug,
                               LocalDateTime invitedAt, LocalDateTime consentedAt, String consentTextVersion,
                               boolean canAccept, boolean canDecline, boolean canWithdraw) {}

    /** Admin chỉ đọc: không có email, tên rút gọn. */
    public record AdminItem(Integer id, Integer partnerId, String centreName, Integer talentProfileId, String tutorDisplayName,
                            boolean managedProfile, String status, LocalDateTime invitedAt, LocalDateTime consentedAt,
                            String consentTextVersion, LocalDateTime withdrawnAt, LocalDateTime endedAt) {}

    public record ContactResult(boolean sent) {}
}
