package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.Invite;
import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.ManagedProfile;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.RosterEntry;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.RosterOverview;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Trung tâm gia sư đăng hộ, phía trung tâm (docs/TALENT_PLAN.md Phase 2b). Chỉ tổ chức org_type TUTOR_CENTER đang theo luật Lite.
 * partnerId luôn lấy từ token, không bao giờ từ request.
 *
 * <p><b>Không lộ gia sư:</b> trung tâm chỉ thấy tên + email do chính mình gõ khi mời. Mời một email chưa có hồ sơ và mời một email
 * đã có hồ sơ cho ra CÙNG một phản hồi, nên API không thành công cụ dò "email này có tài khoản Talent không". Không có email nào
 * của gia sư từ phía hệ thống đi ngược về trung tâm.</p>
 *
 * <p><b>Giới hạn:</b> số dòng sống (mời + đã đồng ý) tối đa {@code app.talent.roster-max} (mặc định 50); số lời mời gửi mỗi 24 giờ
 * tối đa {@code app.talent.roster-invites-per-day} (mặc định 20); gửi lại một lời mời cách lần trước tối thiểu 24 giờ; gia sư đã
 * từ chối thì chờ {@code app.talent.roster-decline-cooldown-days} (mặc định 90) mới mời lại; một gia sư nhận tối đa 5 thư mời
 * đăng hộ mỗi 24 giờ từ mọi trung tâm (vượt thì dòng vẫn tạo nhưng thư không gửi, không báo lỗi để không lộ gì).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentRosterService {

    public static final String TUTOR_CENTER_ONLY = "TALENT_ROSTER_TUTOR_CENTER_ONLY";
    public static final String ROSTER_FULL = "TALENT_ROSTER_FULL";
    public static final String INVITE_RATE_LIMIT = "TALENT_ROSTER_INVITE_RATE_LIMIT";
    public static final String DECLINED_COOLDOWN = "TALENT_ROSTER_DECLINED_COOLDOWN";
    public static final String RESEND_TOO_SOON = "TALENT_ROSTER_RESEND_TOO_SOON";
    public static final String NOT_RESENDABLE = "TALENT_ROSTER_NOT_RESENDABLE";
    public static final String MANAGED_NEEDS_SUBJECT = "TALENT_ROSTER_MANAGED_NEEDS_SUBJECT";

    /** Số thư mời đăng hộ tối đa một gia sư nhận mỗi 24 giờ, từ mọi trung tâm. */
    static final int MAX_MAILS_PER_TUTOR_PER_DAY = 5;
    private static final int LIST_LIMIT = 200;

    private final PartnerRepository partners;
    private final TalentPosterAccess posterAccess;
    private final TalentProfileRepository profiles;
    private final TalentRosterRepository roster;
    private final TalentRosterConsentService consent;
    private final TalentPublicTutorService publicTutors;
    private final ApplicationEventPublisher events;

    @Value("${app.talent.roster-max:50}")
    private int rosterMax;

    @Value("${app.talent.roster-invites-per-day:20}")
    private int invitesPerDay;

    @Value("${app.talent.roster-decline-cooldown-days:90}")
    private int declineCooldownDays;

    // ───────────────────────────── đọc ─────────────────────────────

    @Transactional(readOnly = true)
    public RosterOverview overview(Integer partnerId) {
        Partner org = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        assertTutorCenter(org);
        List<TalentRoster> rows = roster.findByPartnerIdOrderByIdDesc(partnerId).stream().limit(LIST_LIMIT).toList();
        Map<Integer, TalentProfile> byId = profiles.findAllById(rows.stream().map(TalentRoster::getTalentProfileId).distinct().toList())
                .stream().collect(Collectors.toMap(TalentProfile::getId, Function.identity()));
        List<RosterEntry> entries = rows.stream().map(r -> entry(r, byId.get(r.getTalentProfileId()))).toList();
        int used = (int) roster.countByPartnerIdAndStatusIn(partnerId, EnumSet.of(TalentRosterStatus.INVITED, TalentRosterStatus.CONSENTED));
        long sent = roster.countByPartnerIdAndInvitedAtAfter(partnerId, LocalDateTime.now().minusHours(24));
        return new RosterOverview(entries, used, rosterMax, (int) Math.max(0, invitesPerDay - sent));
    }

    // ───────────────────────────── mời ─────────────────────────────

    @Transactional
    public RosterEntry invite(Integer partnerId, Invite request) {
        Partner org = lockTutorCenter(partnerId);
        String email = normalize(request.email());
        TalentProfile profile = profiles.findByEmail(email).orElse(null);
        return inviteInternal(org, email, request.name().trim(), profile, () -> newProfile(email, request.name().trim(), null));
    }

    /** Tạo hồ sơ đăng hộ cho gia sư chưa có tài khoản rồi mời. Email đã có hồ sơ khác: bỏ qua dữ liệu hồ sơ, chỉ mời. */
    @Transactional
    public RosterEntry createManaged(Integer partnerId, ManagedProfile request) {
        Partner org = lockTutorCenter(partnerId);
        String email = normalize(request.email());
        TalentProfile existing = profiles.findByEmail(email).orElse(null);
        if (existing != null && partnerId.equals(existing.getManagedByPartnerId())) {
            // Hồ sơ của chính trung tâm này: cho sửa. Nội dung đã công khai (nếu có) vẫn qua lại bộ lọc liên hệ.
            applyManaged(existing, request);
            profiles.save(existing);
        }
        return inviteInternal(org, email, request.fullName().trim(), existing, () -> {
            TalentProfile created = newProfile(email, request.fullName().trim(), partnerId);
            applyManaged(created, request);
            return created;
        });
    }

    private RosterEntry inviteInternal(Partner org, String email, String name, TalentProfile profile,
                                       java.util.function.Supplier<TalentProfile> create) {
        Integer partnerId = org.getId();
        if (profile != null) {
            TalentRoster live = roster.findFirstByPartnerIdAndTalentProfileIdAndStatusIn(partnerId, profile.getId(),
                    EnumSet.of(TalentRosterStatus.INVITED, TalentRosterStatus.CONSENTED)).orElse(null);
            if (live != null) return entry(live, profile);
            roster.findFirstByPartnerIdAndTalentProfileIdAndStatusOrderByEndedAtDesc(partnerId, profile.getId(), TalentRosterStatus.DECLINED)
                    .filter(r -> r.getEndedAt() != null && r.getEndedAt().isAfter(LocalDateTime.now().minusDays(declineCooldownDays)))
                    .ifPresent(r -> {
                        throw new BusinessException(DECLINED_COOLDOWN, "This tutor declined your invitation recently. "
                                + "You can invite them again after " + declineCooldownDays + " days.",
                                Map.of("days", declineCooldownDays));
                    });
        }
        assertCapacity(org);
        TalentProfile target = profile != null ? profile : profiles.save(create.get());
        LocalDateTime now = LocalDateTime.now();
        TalentRoster row = TalentRoster.builder().partnerId(partnerId).talentProfileId(target.getId())
                .status(TalentRosterStatus.INVITED).invitedName(name).invitedEmail(email).invitedAt(now).build();
        String raw = consent.issueToken(row);
        TalentRoster saved = roster.save(row);
        boolean tutorCapped = roster.countByTalentProfileIdAndInvitedAtAfter(target.getId(), now.minusHours(24)) > MAX_MAILS_PER_TUTOR_PER_DAY;
        if (tutorCapped) {
            log.warn("Roster invite mail skipped (tutor cap): roster={}", saved.getId());
        } else {
            events.publishEvent(new TalentRosterEvents.Invited(saved.getId(), raw));
        }
        log.info("Roster invite: roster={}, partner={}, profile={}", saved.getId(), partnerId, target.getId());
        return entry(saved, target);
    }

    @Transactional
    public RosterEntry resend(Integer partnerId, Integer rosterId) {
        Partner org = lockTutorCenter(partnerId);
        TalentRoster row = roster.findByIdAndPartnerId(rosterId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roster entry not found."));
        if (row.getStatus() != TalentRosterStatus.INVITED) {
            throw new BusinessException(NOT_RESENDABLE, "Only a pending invitation can be sent again.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (row.getInvitedAt().isAfter(now.minusHours(24))) {
            throw new BusinessException(RESEND_TOO_SOON, "An invitation can be sent again 24 hours after the last one.");
        }
        assertInviteQuota(org);
        TalentProfile profile = profiles.findById(row.getTalentProfileId()).orElseThrow(() -> new ResourceNotFoundException("Roster entry not found."));
        String raw = consent.issueToken(row);
        row.setInvitedAt(now);
        roster.save(row);
        if (roster.countByTalentProfileIdAndInvitedAtAfter(profile.getId(), now.minusHours(24)) <= MAX_MAILS_PER_TUTOR_PER_DAY) {
            events.publishEvent(new TalentRosterEvents.Invited(row.getId(), raw));
        }
        return entry(row, profile);
    }

    /**
     * Gỡ gia sư khỏi danh sách. Dòng đang sống thành REVOKED (hồ sơ ẩn ngay); hồ sơ do trung tâm tạo hộ mà không còn ai đại diện
     * và chưa có đơn ứng tuyển thì xoá luôn dữ liệu. Dòng WITHDRAWN của hồ sơ đăng hộ: dọn hồ sơ đó. Các dòng đã kết thúc khác
     * giữ làm nhật ký đồng ý.
     */
    @Transactional
    public void remove(Integer partnerId, Integer rosterId) {
        Partner org = lockTutorCenter(partnerId);
        TalentRoster row = roster.findByIdAndPartnerId(rosterId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roster entry not found."));
        if (row.getStatus().isLive()) {
            consent.end(row, TalentRosterStatus.REVOKED);
        } else if (row.getStatus() == TalentRosterStatus.WITHDRAWN) {
            consent.eraseManagedIfOrphan(row.getTalentProfileId(), partnerId);
        }
    }

    // ───────────────────────────── luật ─────────────────────────────

    private Partner lockTutorCenter(Integer partnerId) {
        // Khoá tổ chức: hai lời mời đồng thời không cùng lọt qua hạn mức.
        Partner org = partners.lockById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        assertTutorCenter(org);
        return org;
    }

    private void assertTutorCenter(Partner org) {
        if (org.getOrgType() != TalentOrgType.TUTOR_CENTER || org.getStatus() != PartnerStatus.ACTIVATE
                || !posterAccess.usesLiteRules(org)) {
            throw new BusinessException(TUTOR_CENTER_ONLY, "Only Talent Lite tutoring centres can manage a tutor roster.");
        }
    }

    private void assertCapacity(Partner org) {
        long live = roster.countByPartnerIdAndStatusIn(org.getId(), EnumSet.of(TalentRosterStatus.INVITED, TalentRosterStatus.CONSENTED));
        if (live >= rosterMax) {
            throw new BusinessException(ROSTER_FULL, "Your roster is full (" + rosterMax + " tutors). Remove someone first.",
                    Map.of("limit", rosterMax));
        }
        assertInviteQuota(org);
    }

    private void assertInviteQuota(Partner org) {
        if (roster.countByPartnerIdAndInvitedAtAfter(org.getId(), LocalDateTime.now().minusHours(24)) >= invitesPerDay) {
            throw new BusinessException(INVITE_RATE_LIMIT, "You can send up to " + invitesPerDay
                    + " invitations per day. Try again tomorrow.", Map.of("limit", invitesPerDay));
        }
    }

    // ───────────────────────────── hồ sơ đăng hộ ─────────────────────────────

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private TalentProfile newProfile(String email, String fullName, Integer managedBy) {
        return TalentProfile.builder().email(email).fullName(fullName).openToWork(true).country("VN")
                .managedByPartnerId(managedBy).build();
    }

    /** Chỉ các trường tối thiểu; không SĐT, CV, toạ độ. Công khai nhưng KHÔNG có liên hệ ngoài hệ thống trong chữ. */
    private void applyManaged(TalentProfile profile, ManagedProfile r) {
        profile.setFullName(r.fullName().trim());
        String subjects = TalentTutoringCodes.subjects(r.subjects());
        if (subjects == null) {
            throw new BusinessException(MANAGED_NEEDS_SUBJECT, "Pick at least one subject for the profile.");
        }
        profile.setSubjects(subjects);
        profile.setGradeLevels(TalentTutoringCodes.gradeLevels(r.gradeLevels()));
        profile.setAvailability(TalentTutoringCodes.scheduleSlots(r.availability()));
        profile.setProvince(blankToNull(r.province()));
        profile.setHeadline(blankToNull(r.headline()));
        profile.setBio(blankToNull(r.bio()));
        profile.setTeachOnline(Boolean.TRUE.equals(r.teachOnline()));
        profile.setOpenToWork(true);
        TalentPublicTutorService.assertNoContactInText(profile);
        publicTutors.ensureSlug(profile);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private RosterEntry entry(TalentRoster r, TalentProfile p) {
        boolean managed = p != null && r.getPartnerId().equals(p.getManagedByPartnerId());
        boolean visible = r.getStatus() == TalentRosterStatus.CONSENTED && p != null && profiles.count(
                TalentPublicTutorService.visible().and((root, q, cb) -> cb.equal(root.get("id"), p.getId()))) > 0;
        boolean pending = r.getStatus() == TalentRosterStatus.INVITED;
        return new RosterEntry(r.getId(), r.getStatus().name(), r.getInvitedName(), r.getInvitedEmail(), managed, visible,
                visible ? p.getPublicSlug() : null, r.getInvitedAt(), r.getConsentedAt(), r.getEndedAt(), r.getTokenExpiresAt(),
                pending && r.getInvitedAt() != null && r.getInvitedAt().isBefore(LocalDateTime.now().minusHours(24)));
    }
}
