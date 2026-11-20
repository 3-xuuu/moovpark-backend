package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.ConsentView;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.ManagedPreview;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.MyRosterItem;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Phía gia sư của đăng hộ (docs/TALENT_PLAN.md Phase 2b): trang đồng ý theo token trong link email (không đăng nhập) và mục
 * "Trung tâm đại diện" trong /me (đăng nhập). Hai đường đi cùng một bộ chuyển trạng thái.
 *
 * <p><b>Token:</b> 32 byte ngẫu nhiên (base64url), DB chỉ giữ SHA-256, hạn 14 ngày khi đang mời. Đồng ý xong hạn kéo dài để link
 * trong thư xác nhận còn dùng để RÚT (gia sư đăng hộ không có tài khoản vẫn rút được). Mọi trạng thái kết thúc xoá hash nên link
 * chết ngay: dùng lại, hết hạn, sai đều trả cùng một 404, không phân biệt, không gợi ý.</p>
 *
 * <p><b>Không lộ dữ liệu:</b> người cầm token chỉ thấy tên trung tâm, trạng thái và tên do TRUNG TÂM gõ; riêng hồ sơ do trung tâm
 * tạo hộ có thêm bản xem trước đúng nội dung sẽ công khai (chính trung tâm đã gõ). Không bao giờ có email, SĐT, CV của hồ sơ.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentRosterConsentService {

    /** Phiên bản câu chữ đồng ý (khớp chữ ở trang /roster/consent). Đổi câu chữ thì đổi hằng này để nhật ký còn biết gia sư đã thấy bản nào. */
    public static final String CONSENT_TEXT_VERSION = "2026-11-20";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TalentRosterRepository roster;
    private final TalentProfileRepository profiles;
    private final PartnerRepository partners;
    private final TalentRosterDirectory directory;
    private final TalentPrivacyService privacy;
    private final JobApplicationRepository applications;
    private final ApplicationEventPublisher events;

    /** Hạn link khi đang mời. */
    @Value("${app.talent.roster-token-days:14}")
    private int inviteDays;

    /** Hạn link sau khi đồng ý: dùng để rút khỏi danh sách. */
    @Value("${app.talent.roster-manage-days:365}")
    private int manageDays;

    // ───────────────────────────── token ─────────────────────────────

    /** Cấp token mới cho dòng (token cũ chết). @return token thô, chỉ đưa vào thư. */
    String issueToken(TalentRoster row) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        row.setTokenHash(hash(raw));
        row.setTokenExpiresAt(LocalDateTime.now().plusDays(inviteDays));
        return raw;
    }

    static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static ResourceNotFoundException invalid() {
        return new ResourceNotFoundException("This link is invalid or has expired.");
    }

    private TalentRoster resolve(String raw) {
        if (raw == null || raw.length() < 20 || raw.length() > 100) throw invalid();
        TalentRoster row = roster.findByTokenHash(hash(raw)).orElseThrow(TalentRosterConsentService::invalid);
        if (row.getTokenExpiresAt() == null || row.getTokenExpiresAt().isBefore(LocalDateTime.now())) throw invalid();
        if (!row.getStatus().isLive()) throw invalid();
        requireActiveCentre(row);
        return row;
    }

    private Partner requireActiveCentre(TalentRoster row) {
        Partner org = partners.findById(row.getPartnerId()).orElseThrow(TalentRosterConsentService::invalid);
        if (org.getStatus() != PartnerStatus.ACTIVATE) throw invalid();
        return org;
    }

    // ───────────────────────────── theo token (không đăng nhập) ─────────────────────────────

    @Transactional(readOnly = true)
    public ConsentView view(String token) {
        return view(resolve(token));
    }

    @Transactional
    public ConsentView accept(String token, String clientIp) {
        TalentRoster row = resolve(token);
        applyAccept(row, clientIp, token);
        return view(row);
    }

    @Transactional
    public ConsentView decline(String token) {
        TalentRoster row = resolve(token);
        applyDecline(row);
        return ended(row);
    }

    @Transactional
    public ConsentView withdraw(String token) {
        TalentRoster row = resolve(token);
        applyWithdraw(row);
        return ended(row);
    }

    // ───────────────────────────── trong /me (đã đăng nhập) ─────────────────────────────

    @Transactional(readOnly = true)
    public List<MyRosterItem> mine(Integer profileId) {
        List<TalentRoster> rows = roster.findByTalentProfileIdOrderByIdDesc(profileId);
        var orgs = partners.findAllById(rows.stream().map(TalentRoster::getPartnerId).distinct().toList()).stream()
                .collect(java.util.stream.Collectors.toMap(Partner::getId, p -> p));
        return rows.stream().filter(r -> orgs.containsKey(r.getPartnerId())).map(r -> {
            Partner org = orgs.get(r.getPartnerId());
            boolean live = r.getStatus().isLive() && org.getStatus() == PartnerStatus.ACTIVATE;
            return new MyRosterItem(r.getId(), r.getStatus().name(), org.getName(), directory.isVerified(org), org.getSlug(),
                    r.getInvitedAt(), r.getConsentedAt(), r.getConsentTextVersion(),
                    live && r.getStatus() == TalentRosterStatus.INVITED, live && r.getStatus() == TalentRosterStatus.INVITED,
                    live && r.getStatus() == TalentRosterStatus.CONSENTED);
        }).toList();
    }

    @Transactional
    public void acceptMine(Integer profileId, Integer rosterId, String clientIp) {
        applyAccept(mineRow(profileId, rosterId), clientIp, null);
    }

    @Transactional
    public void declineMine(Integer profileId, Integer rosterId) {
        applyDecline(mineRow(profileId, rosterId));
    }

    @Transactional
    public void withdrawMine(Integer profileId, Integer rosterId) {
        applyWithdraw(mineRow(profileId, rosterId));
    }

    private TalentRoster mineRow(Integer profileId, Integer rosterId) {
        TalentRoster row = roster.findByIdAndTalentProfileId(rosterId, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Roster entry not found."));
        if (!row.getStatus().isLive()) throw new ResourceNotFoundException("Roster entry not found.");
        requireActiveCentre(row);
        return row;
    }

    // ───────────────────────────── chuyển trạng thái ─────────────────────────────

    /** INVITED -> CONSENTED. Đã CONSENTED thì không làm lại (dùng lại link không đổi thời điểm đồng ý). */
    private void applyAccept(TalentRoster row, String clientIp, String rawToken) {
        if (row.getStatus() == TalentRosterStatus.CONSENTED) return;
        TalentProfile profile = profiles.findById(row.getTalentProfileId()).orElseThrow(TalentRosterConsentService::invalid);
        row.setStatus(TalentRosterStatus.CONSENTED);
        row.setConsentedAt(LocalDateTime.now());
        row.setConsentTextVersion(CONSENT_TEXT_VERSION);
        row.setConsentIpHash(clientIp == null || clientIp.isBlank() ? null : IdentityBlindIndex.hashOf("ip:" + clientIp));
        // Link trong thư sau đó dùng để rút: kéo dài hạn; đăng nhập /me thì không cần link.
        if (row.getTokenHash() != null) row.setTokenExpiresAt(LocalDateTime.now().plusDays(manageDays));
        roster.save(row);
        if (profile.getManagedByPartnerId() != null && profile.getManagedByPartnerId().equals(row.getPartnerId())) {
            // Đồng ý đăng hộ cũng là đồng ý công khai hồ sơ trung tâm đã tạo: hiện ngay (điều kiện nằm ở TalentPublicTutorService#visible).
            profile.setOpenToWork(true);
            profiles.save(profile);
        }
        log.info("Roster consent: roster={}, partner={}, profile={}", row.getId(), row.getPartnerId(), row.getTalentProfileId());
        events.publishEvent(new TalentRosterEvents.Consented(row.getId(), rawToken));
        events.publishEvent(new TalentRosterEvents.Responded(row.getPartnerId(), row.getInvitedName(), TalentRosterEvents.Outcome.CONSENTED));
    }

    private void applyDecline(TalentRoster row) {
        if (row.getStatus() != TalentRosterStatus.INVITED) throw invalid();
        var responded = new TalentRosterEvents.Responded(row.getPartnerId(), row.getInvitedName(), TalentRosterEvents.Outcome.DECLINED);
        end(row, TalentRosterStatus.DECLINED);
        events.publishEvent(responded);
    }

    private void applyWithdraw(TalentRoster row) {
        if (row.getStatus() != TalentRosterStatus.CONSENTED) throw invalid();
        var responded = new TalentRosterEvents.Responded(row.getPartnerId(), row.getInvitedName(), TalentRosterEvents.Outcome.WITHDRAWN);
        end(row, TalentRosterStatus.WITHDRAWN);
        events.publishEvent(responded);
    }

    /**
     * Kết thúc một dòng (gia sư từ chối / rút, hoặc trung tâm gỡ): hồ sơ ẩn ngay vì điều kiện hiển thị tính lúc truy vấn. Hồ sơ do
     * trung tâm tạo hộ mà không còn dòng sống nào và chưa có đơn ứng tuyển thì xoá luôn dữ liệu, trừ khi gia sư chỉ RÚT: khi đó
     * giữ (đang ẩn) để gia sư tự quyết xoá (DELETE /me) hoặc trung tâm gỡ hẳn.
     */
    @Transactional
    public void end(TalentRoster row, TalentRosterStatus terminal) {
        row.end(terminal);
        roster.save(row);
        if (terminal != TalentRosterStatus.WITHDRAWN) eraseManagedIfOrphan(row.getTalentProfileId(), row.getPartnerId());
        log.info("Roster ended: roster={}, partner={}, profile={}, status={}", row.getId(), row.getPartnerId(),
                row.getTalentProfileId(), terminal);
    }

    /** @return true nếu đã xoá hồ sơ đăng hộ. */
    @Transactional
    public boolean eraseManagedIfOrphan(Integer profileId, Integer partnerId) {
        TalentProfile profile = profiles.findById(profileId).orElse(null);
        if (profile == null || !partnerId.equals(profile.getManagedByPartnerId())) return false;
        boolean otherLive = roster.findByTalentProfileIdOrderByIdDesc(profileId).stream().anyMatch(r -> r.getStatus().isLive());
        if (otherLive || !applications.findByTalentProfileIdOrderByCreatedAtDesc(profileId).isEmpty()) return false;
        privacy.erase(profile);
        return true;
    }

    // ───────────────────────────── view ─────────────────────────────

    private ConsentView view(TalentRoster row) {
        Partner org = partners.findById(row.getPartnerId()).orElseThrow(TalentRosterConsentService::invalid);
        TalentProfile profile = profiles.findById(row.getTalentProfileId()).orElseThrow(TalentRosterConsentService::invalid);
        boolean managed = row.getPartnerId().equals(profile.getManagedByPartnerId());
        ManagedPreview preview = managed ? new ManagedPreview(TalentTutorNames.display(profile.getFullName()), profile.getHeadline(),
                profile.getBio(), TalentTutoringCodes.split(profile.getSubjects()), TalentTutoringCodes.split(profile.getGradeLevels()),
                profile.getProvince(), TalentTutoringCodes.split(profile.getAvailability()), profile.isTeachOnline()) : null;
        boolean invited = row.getStatus() == TalentRosterStatus.INVITED;
        return new ConsentView(row.getStatus().name(), org.getName(), directory.isVerified(org), row.getInvitedName(), managed,
                preview, CONSENT_TEXT_VERSION, row.getTokenExpiresAt(), invited, invited,
                row.getStatus() == TalentRosterStatus.CONSENTED);
    }

    /** Kết quả sau từ chối / rút: link đã chết nên chỉ trả trạng thái mới, không có dữ liệu nào khác. */
    private ConsentView ended(TalentRoster row) {
        Partner org = partners.findById(row.getPartnerId()).orElse(null);
        return new ConsentView(row.getStatus().name(), org == null ? "" : org.getName(), org != null && directory.isVerified(org),
                row.getInvitedName(), false, null, CONSENT_TEXT_VERSION, null, false, false, false);
    }
}
