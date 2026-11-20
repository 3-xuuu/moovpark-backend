package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.AdminItem;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Danh sách chỉ đọc cho admin hệ thống: ai mời ai, đồng ý lúc nào, bản câu chữ nào. Không email, tên gia sư rút gọn. */
@Service
@RequiredArgsConstructor
public class TalentRosterAdminService {

    private final TalentRosterRepository roster;
    private final PartnerRepository partners;
    private final TalentProfileRepository profiles;

    @Transactional(readOnly = true)
    public Page<AdminItem> list(TalentRosterStatus status, Pageable pageable) {
        Pageable page = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100));
        Page<TalentRoster> rows = roster.adminList(status, page);
        Map<Integer, Partner> orgs = partners.findAllById(rows.stream().map(TalentRoster::getPartnerId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Function.identity()));
        Map<Integer, TalentProfile> tutors = profiles.findAllById(rows.stream().map(TalentRoster::getTalentProfileId).distinct().toList())
                .stream().collect(Collectors.toMap(TalentProfile::getId, Function.identity()));
        return rows.map(r -> {
            Partner org = orgs.get(r.getPartnerId());
            TalentProfile p = tutors.get(r.getTalentProfileId());
            return new AdminItem(r.getId(), r.getPartnerId(), org == null ? null : org.getName(), r.getTalentProfileId(),
                    p == null ? null : TalentTutorNames.display(p.getFullName()),
                    p != null && r.getPartnerId().equals(p.getManagedByPartnerId()), r.getStatus().name(), r.getInvitedAt(),
                    r.getConsentedAt(), r.getConsentTextVersion(), r.getWithdrawnAt(), r.getEndedAt());
        });
    }
}
