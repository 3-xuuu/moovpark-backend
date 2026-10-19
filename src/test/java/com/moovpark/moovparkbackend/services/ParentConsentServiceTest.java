package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.repositories.ParentConsentRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Audit A13-01/A13-02: sổ đồng ý theo mục đích và cổng AI nháp nhận xét (mặc định tắt). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ParentConsentServiceTest {

    @Autowired ParentConsentService service;
    @Autowired ParentConsentRepository repository;
    @Autowired ParentRepository parentRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired ReportService reportService;

    private Partner center(String name) {
        return partnerRepository.saveAndFlush(Partner.builder().name(name)
                .type(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER).build());
    }

    private Parent parentOf(Partner partner) {
        return parentRepository.saveAndFlush(Parent.builder().partnerId(partner.getId()).fullName("PH").build());
    }

    @Test
    void silenceIsNotConsent_andLatestRowWins() {
        Parent parent = parentOf(center("C1"));

        assertThat(service.status(parent.getId())).hasSize(ConsentPurpose.values().length)
                .allSatisfy(s -> {
                    assertThat(s.granted()).isFalse();
                    assertThat(s.recordedAt()).isNull();
                });
        assertThat(service.hasGranted(parent.getId(), ConsentPurpose.AI_PROCESSING)).isFalse();

        assertThat(service.record(parent.getId(), ConsentPurpose.AI_PROCESSING, true, "APP", "v1", null)).isTrue();
        assertThat(service.hasGranted(parent.getId(), ConsentPurpose.AI_PROCESSING)).isTrue();
        // Cùng giá trị: không ghi thêm dòng.
        assertThat(service.record(parent.getId(), ConsentPurpose.AI_PROCESSING, true, "APP", "v1", null)).isFalse();
        // Rút đồng ý: dòng mới, lịch sử còn nguyên.
        assertThat(service.record(parent.getId(), ConsentPurpose.AI_PROCESSING, false, "APP", "v1", null)).isTrue();
        assertThat(service.hasGranted(parent.getId(), ConsentPurpose.AI_PROCESSING)).isFalse();
        assertThat(repository.findByParentIdOrderByIdDesc(parent.getId())).hasSize(2);
        // Mục đích khác không bị ảnh hưởng.
        assertThat(service.hasGranted(parent.getId(), ConsentPurpose.IMAGE_NAME_PUBLICATION)).isFalse();
    }

    @Test
    void marketingConsentKeepsTheWinbackFlagInSync() {
        Parent parent = parentOf(center("C2"));

        service.record(parent.getId(), ConsentPurpose.MARKETING, true, "PAPER", null, 7);
        Parent after = parentRepository.findById(parent.getId()).orElseThrow();
        assertThat(after.isMarketingConsent()).isTrue();
        // V74 chỉ nhận APP | STAFF cho cột nguồn.
        assertThat(after.getMarketingConsentSource()).isEqualTo("STAFF");

        service.record(parent.getId(), ConsentPurpose.MARKETING, false, "APP", null, null);
        assertThat(parentRepository.findById(parent.getId()).orElseThrow().isMarketingConsent()).isFalse();
    }

    @Test
    void invalidSourceIsRejected() {
        Parent parent = parentOf(center("C3"));
        assertThatThrownBy(() -> service.record(parent.getId(), ConsentPurpose.AI_PROCESSING, true, "EMAIL", null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void staffRecordsPaperConsentOnlyForParentsOfTheirOwnCenter() {
        Partner mine = center("Mine");
        Partner other = center("Other");
        Parent parent = parentOf(mine);

        var states = service.recordByStaff(parent.getId(), Map.of(ConsentPurpose.IMAGE_NAME_PUBLICATION, true),
                "PAPER", "v1", mine.getId(), 42);
        assertThat(states).filteredOn(s -> s.purpose() == ConsentPurpose.IMAGE_NAME_PUBLICATION)
                .singleElement().satisfies(s -> {
                    assertThat(s.granted()).isTrue();
                    assertThat(s.source()).isEqualTo("PAPER");
                });
        assertThat(repository.findByParentIdOrderByIdDesc(parent.getId()).get(0).getActorUserId()).isEqualTo(42);

        assertThatThrownBy(() -> service.recordByStaff(parent.getId(), Map.of(ConsentPurpose.AI_PROCESSING, true),
                "PAPER", null, other.getId(), 42)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.statusByStaff(parent.getId(), other.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        // Nhân viên không được ghi nguồn APP / WEBSITE thay phụ huynh.
        assertThatThrownBy(() -> service.recordByStaff(parent.getId(), Map.of(ConsentPurpose.AI_PROCESSING, true),
                "APP", null, mine.getId(), 42)).isInstanceOf(BusinessException.class);
    }

    @Test
    void aiDraftIsOffByDefault() {
        Partner root = center("AI off");
        var request = new AiDraftRequest(1, 1, null, null, null, null, null, null, null, null, null);
        assertThatThrownBy(() -> reportService.generateAiDraft(request, root.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.getMessage()).contains("AI report draft is off"));
    }
}
