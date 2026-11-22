package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * TC-E-04: staff can send a payment reminder for open tuition charges. Reminders go
 * through the same parent bell/push path as other tuition notifications, so they are
 * persisted. A charge already reminded within {@link #COOLDOWN} is skipped, so a double click or a second
 * staff member does not deliver twice.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TuitionReminderService {

    private final TuitionChargeRepository chargeRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    /** No second reminder for the same charge inside this window (TC-E-04). */
    static final Duration COOLDOWN = Duration.ofHours(24);

    public record Result(int sent, int skippedRecent) {}

    @Transactional
    public Result remind(Collection<Integer> partnerIds, List<Integer> chargeIds) {
        if (chargeIds == null || chargeIds.isEmpty()) return new Result(0, 0);
        Set<Integer> ids = Set.copyOf(chargeIds);
        int sent = 0;
        int skipped = 0;
        for (TuitionCharge charge : chargeRepository.findAllById(ids)) {
            if (!partnerIds.contains(charge.getPartnerId()) || charge.getStatus() != TuitionChargeStatus.DUE) continue;
            if (charge.getParentId() == null) continue;
            Parent parent = parentRepository.findById(charge.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) continue;
            LocalDateTime now = LocalDateTime.now();
            if (chargeRepository.markReminded(charge.getId(), now, now.minus(COOLDOWN)) == 0) {
                skipped++;
                continue;
            }
            Integer rootId = partnerRepository.findById(charge.getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(charge.getPartnerId());
            String lang = tenantLanguageService.uiLangFor(rootId);
            String className = charge.getClassNameSnapshot() == null ? "" : charge.getClassNameSnapshot();
            String money = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.formatMoney(
                    charge.getTotalAmount(), charge.getCurrencyCode(), lang);
            String title = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.TUITION_DUE_TITLE);
            String body = com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.TUITION_DUE_BODY,
                    className, money);
            notificationService.notifyParentUser(rootId, parent.getUserId(), title, body, null);
            sent++;
        }
        log.info("Tuition reminders sent: {}/{} charges, {} skipped (reminded within {})", sent, ids.size(), skipped, COOLDOWN);
        return new Result(sent, skipped);
    }
}
