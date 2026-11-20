package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.Representative;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * "Đại diện bởi": các trung tâm đang đăng hộ mỗi gia sư. MỘT chỗ duy nhất quyết định trung tâm nào được coi là đang đại diện:
 * dòng talent_roster đang CONSENTED VÀ trung tâm còn hoạt động (khoá / ngừng thì gia sư không còn bị gắn tên trung tâm đó).
 */
@Component
@RequiredArgsConstructor
public class TalentRosterDirectory {

    private final TalentRosterRepository roster;
    private final PartnerRepository partners;
    private final TalentPosterAccess posterAccess;

    /** @return profileId -> các trung tâm đại diện (đồng ý sớm nhất trước); gia sư không có đại diện thì không có khoá. */
    public Map<Integer, List<Representative>> representatives(Collection<Integer> profileIds) {
        if (profileIds == null || profileIds.isEmpty()) return Map.of();
        List<TalentRoster> rows = roster.findByTalentProfileIdInAndStatus(profileIds, TalentRosterStatus.CONSENTED);
        if (rows.isEmpty()) return Map.of();
        Map<Integer, Partner> orgs = partners.findAllById(rows.stream().map(TalentRoster::getPartnerId).distinct().toList())
                .stream().filter(p -> p.getStatus() == PartnerStatus.ACTIVATE).collect(Collectors.toMap(Partner::getId, p -> p));
        Map<Integer, List<Representative>> out = new HashMap<>();
        rows.stream()
                .sorted(Comparator.comparing(TalentRoster::getConsentedAt, Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())))
                .forEach(r -> {
                    Partner org = orgs.get(r.getPartnerId());
                    if (org == null) return;
                    out.computeIfAbsent(r.getTalentProfileId(), k -> new java.util.ArrayList<>())
                            .add(new Representative(org.getName(), org.getSlug(), isVerified(org)));
                });
        return out;
    }

    /** Các trung tâm (còn hoạt động) đang đại diện một gia sư, đồng ý sớm nhất trước. Dùng cho form liên hệ qua trung tâm. */
    List<Partner> representingPartners(Integer profileId) {
        List<TalentRoster> rows = roster.findByTalentProfileIdInAndStatus(List.of(profileId), TalentRosterStatus.CONSENTED);
        Map<Integer, Partner> orgs = partners.findAllById(rows.stream().map(TalentRoster::getPartnerId).distinct().toList())
                .stream().filter(p -> p.getStatus() == PartnerStatus.ACTIVATE).collect(Collectors.toMap(Partner::getId, p -> p));
        return rows.stream()
                .sorted(Comparator.comparing(TalentRoster::getConsentedAt, Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())))
                .map(r -> orgs.get(r.getPartnerId())).filter(java.util.Objects::nonNull).toList();
    }

    public boolean isRepresented(Integer profileId) {
        return !representatives(List.of(profileId)).isEmpty();
    }

    /** Cùng luật huy hiệu của tin tuyển: GPKD đã xác minh, hoặc khách MoovOS. */
    boolean isVerified(Partner org) {
        return org.getVerifiedAt() != null || !posterAccess.usesLiteRules(org);
    }
}
