package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Buổi dư cuối khoá (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5 {@code leftover_rule}). Với {@code completion.leftoverRule =
 * CARRY_TO_NEXT}, khi thẻ của khoá mới được cấp cho đơn sinh từ một đề nghị tái tục đã nhận, số buổi còn lại trên thẻ của lớp cũ
 * chuyển sang thẻ mới. Các luật khác ({@code KEEP}, {@code FORFEIT}) không đụng tới ở đây — {@code FORFEIT} xử lý lúc chốt kết quả
 * cuối khoá ({@link ClassEndService}).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RenewalCarryService {

    public static final String KEEP = "KEEP";
    public static final String FORFEIT = "FORFEIT";
    public static final String CARRY_TO_NEXT = "CARRY_TO_NEXT";

    private final RenewalOfferRepository offerRepository;
    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final MoovPassKeyRepository keyRepository;
    private final EnrollmentTerms enrollmentTerms;
    private final SessionLedgerService ledgerService;

    /** Luật buổi dư theo điều khoản của từng ghi danh; mặc định KEEP (giữ nguyên, không tự chuyển hay xoá). */
    @Transactional(readOnly = true)
    public String leftoverRule(ClassEntity clazz, Integer studentId) {
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (root == null) return KEEP;
        Integer branch = root.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
        return enrollmentTerms.of(studentId, clazz.getId(), root, branch, clazz.getCourseId())
                .textValue(KEEP, "completion", "leftoverRule");
    }

    /**
     * Gọi ngay sau khi cấp thẻ cho một đơn. Không phải đơn tái tục, luật khác CARRY_TO_NEXT, hoặc thẻ cũ hết buổi thì không làm gì.
     *
     * @return số buổi đã chuyển sang thẻ mới
     */
    @Transactional
    public int carryInto(MoovPassKey newKey, RegistrationRequest registration) {
        if (newKey == null || registration == null || registration.getId() == null) return 0;
        RenewalOffer offer = offerRepository.findFirstByRegistrationRequestId(registration.getId()).orElse(null);
        if (offer == null || offer.getStatus() != RenewalOfferStatus.ACCEPTED) return 0;
        ClassEntity from = classRepository.findById(offer.getFromClassId()).orElse(null);
        if (from == null || !CARRY_TO_NEXT.equals(leftoverRule(from, offer.getStudentId()))) return 0;

        List<MoovPassKey> oldKeys = keyRepository.findLiveSessionKeysForUpdate(offer.getStudentId(), offer.getFromClassId());
        int carried = 0;
        for (MoovPassKey old : oldKeys) {
            int remaining = old.getRemainingSessions();
            if (remaining <= 0 || old.getId().equals(newKey.getId())) continue;
            ledgerService.carryOver(old, newKey, remaining, "Leftover sessions carried to the next course", offer.getId());
            carried += remaining;
        }
        if (carried > 0) {
            log.info("Renewal carry: {} session(s) of student {} moved from class {} to class {}",
                    carried, offer.getStudentId(), offer.getFromClassId(), offer.getToClassId());
        }
        return carried;
    }
}
