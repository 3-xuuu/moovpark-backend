package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.services.AcademicPolicyService;
import com.moovpark.moovparkbackend.services.ClassEndService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.RenewalOfferService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import com.moovpark.moovparkbackend.dto.request.ClassEndRequests.CompleteRequest;
import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.AcceptRequest;
import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.OfferRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L4/L5: buổi dư cuối khoá theo {@code completion.leftoverRule} — CARRY_TO_NEXT chuyển buổi còn lại
 * sang thẻ của khoá mới khi nhận đề nghị tái tục; FORFEIT xoá buổi còn lại lúc chốt kết quả; mặc định KEEP không đụng gì.
 */
class LeftoverRuleIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired AcademicPolicyService policies;
    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired SessionLedgerService ledger;
    @Autowired SessionLedgerRepository ledgerRepository;
    @Autowired RenewalOfferService offerService;
    @Autowired RenewalOfferRepository offerRepository;
    @Autowired RegistrationService registrationService;
    @Autowired MoovPassKeyService moovPassKeyService;
    @Autowired com.moovpark.moovparkbackend.services.RenewalCarryService renewalCarryService;
    @Autowired ClassEndService classEndService;

    private final class Setup {
        final Partner root = rootCenter("Left" + uid());
        final User owner = ownerUserOf(root);
        final User parentUser = parentOf(root);
        final Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        final Student student = studentOf(root, parent.getId());
        final ClassEntity from;
        final ClassEntity next;
        final MoovPassKey oldKey;

        Setup(String rule) throws Exception {
            if (rule != null) {
                var draft = policies.create(root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, root.getId(), null,
                        JSON.readTree("{\"completion\":{\"leftoverRule\":\"" + rule + "\"}}")));
                policies.publish(root.getId(), null, draft.id());
            }
            ClassEntity f = classOf(root);
            f.setEndDate(LocalDate.now().minusDays(1));
            from = classRepository.save(f);
            ClassEntity n = classOf(root);
            n.setCapacity(10);
            next = classRepository.save(n);
            enrollStudent(student, from);
            oldKey = keyRepository.save(MoovPassKey.builder()
                    .partnerId(root.getId()).classId(from.getId()).studentId(student.getId())
                    .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                    .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
            ledger.recordPurchase(oldKey, 10, "TEST", null, null);
            // Đã học 7 buổi: bút toán tiêu -7 và bản sao trên thẻ còn 3, khớp nhau.
            ledgerRepository.save(SessionLedgerEntry.builder().studentId(student.getId()).classId(from.getId())
                    .moovPassKeyId(oldKey.getId()).entryType(LedgerEntryType.CONSUME).quantity(-7).refType("TEST").build());
            oldKey.setRemainingSessions(3);
            keyRepository.save(oldKey);
        }

        int remaining(MoovPassKey key) {
            return keyRepository.findById(key.getId()).orElseThrow().getRemainingSessions();
        }
    }

    /** Chỉ kiểm các thẻ của test này: truy vấn đối chiếu là toàn hệ thống, thẻ lệch của test khác không được làm test này hỏng. */
    private java.util.List<Object> outOfBalanceAmong(MoovPassKey... keys) {
        java.util.Set<Integer> mine = new java.util.HashSet<>();
        for (MoovPassKey k : keys) mine.add(k.getId());
        return ledger.findKeysOutOfBalance().stream().filter(row -> mine.contains(((Number) row[0]).intValue()))
                .map(row -> (Object) row).toList();
    }

    @Test
    @DisplayName("L4: CARRY_TO_NEXT — nhận đề nghị tái tục rồi cấp thẻ khoá mới → buổi dư của thẻ cũ chuyển sang thẻ mới, sổ vẫn khớp")
    void carryToNextMovesLeftoverSessions() throws Exception {
        Setup s = new Setup("CARRY_TO_NEXT");
        var created = offerService.create(List.of(new OfferRequest(s.student.getId(), s.from.getId(), s.next.getId(), null)),
                s.root.getId(), null, null);
        assertThat(created.failures()).isEmpty();
        int offerId = created.created().get(0).id();
        String version = registrationService.registrationTerms(s.student.getId(), s.next.getId()).version();
        offerService.accept(offerId, s.parent.getId(), new AcceptRequest(true, version));
        RenewalOffer offer = offerRepository.findById(offerId).orElseThrow();
        var registration = registrationRequestRepository.findById(offer.getRegistrationRequestId()).orElseThrow();

        // Thẻ khoá mới như lúc cấp sau khi thu tiền (cấp thẻ thật phụ thuộc gói MoovPass của trung tâm, không thuộc phạm vi test này).
        MoovPassKey newKey = keyRepository.save(MoovPassKey.builder()
                .partnerId(s.root.getId()).classId(s.next.getId()).studentId(s.student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                .keyCode("N" + uid()).generatedAt(LocalDateTime.now()).build());
        ledger.recordPurchase(newKey, 10, "REGISTRATION", registration.getId(), null);

        int carried = renewalCarryService.carryInto(newKey, registration);

        assertThat(carried).isEqualTo(3);
        newKey = keyRepository.findById(newKey.getId()).orElseThrow();
        assertThat(s.remaining(s.oldKey)).isZero();
        assertThat(s.remaining(newKey)).as("10 bought + 3 carried").isEqualTo(13);
        assertThat(outOfBalanceAmong(s.oldKey, newKey)).as("ledger still matches both keys").isEmpty();
    }

    @Test
    @DisplayName("L4: mặc định KEEP — cấp thẻ khoá mới không đụng buổi dư của thẻ cũ")
    void keepIsTheDefault() throws Exception {
        Setup s = new Setup(null);
        var created = offerService.create(List.of(new OfferRequest(s.student.getId(), s.from.getId(), s.next.getId(), null)),
                s.root.getId(), null, null);
        int offerId = created.created().get(0).id();
        String version = registrationService.registrationTerms(s.student.getId(), s.next.getId()).version();
        offerService.accept(offerId, s.parent.getId(), new AcceptRequest(true, version));
        var registration = registrationRequestRepository.findById(
                offerRepository.findById(offerId).orElseThrow().getRegistrationRequestId()).orElseThrow();

        moovPassKeyService.issueBundledForRegistration(registration, 10);

        assertThat(s.remaining(s.oldKey)).isEqualTo(3);
    }

    @Test
    @DisplayName("L4: FORFEIT — chốt kết quả cuối khoá xoá buổi còn lại của lớp, sổ vẫn khớp")
    void forfeitClearsLeftoverWhenResultsAreConfirmed() throws Exception {
        Setup s = new Setup("FORFEIT");

        classEndService.complete(s.from.getId(), new CompleteRequest(null, null), s.root.getId(), null, null);

        assertThat(s.remaining(s.oldKey)).isZero();
        assertThat(outOfBalanceAmong(s.oldKey)).isEmpty();
    }
}
