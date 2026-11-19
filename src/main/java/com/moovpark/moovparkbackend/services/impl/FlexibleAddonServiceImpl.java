package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.CatalogItem;
import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.EntitlementView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.FlexibleAddonSubscription;
import com.moovpark.moovparkbackend.models.FlexibleAddonSubscription.Source;
import com.moovpark.moovparkbackend.models.FlexibleAddonSubscription.Status;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.FlexibleAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FlexibleAddonServiceImpl implements FlexibleAddonService {

    public static final String RENEWAL_MODE = "PAYMENT_CONFIRMATION_REQUIRED";
    public static final String TALENT_TERMS_VERSION = "talent-launch-2026-09";

    private final PartnerRepository partnerRepository;
    private final FlexibleAddonSubscriptionRepository repository;
    // Xả cache ISR của trang public khi add-on Website bật (§9.1). AFTER_COMMIT + @Async
    // nằm trong RevalidationService, nên gọi ở đây không ghép HTTP vào transaction.
    private final com.moovpark.moovparkbackend.services.RevalidationService revalidationService;

    @Override
    public List<CatalogItem> getCatalog() {
        return Arrays.stream(FlexibleAddonCode.values()).map(code -> new CatalogItem(
                code.name(), code.displayName(),
                code.monthlyPriceVnd(), code.monthlyPriceUsdCents(),
                code.listPriceVnd(), code.listPriceUsdCents(),
                code.discountPercent(), code.trialMonths(), RENEWAL_MODE,
                code == FlexibleAddonCode.TALENT_NETWORK ? TALENT_TERMS_VERSION : null,
                featuresFor(code)
        )).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntitlementView> getEntitlements(Integer callerPartnerId) {
        Partner root = resolveRoot(callerPartnerId);
        Map<FlexibleAddonCode, FlexibleAddonSubscription> stored = new EnumMap<>(FlexibleAddonCode.class);
        repository.findByRootPartnerId(root.getId()).forEach(e -> stored.put(e.getAddonCode(), e));
        return Arrays.stream(FlexibleAddonCode.values())
                .map(code -> toView(root, code, stored.get(code)))
                .toList();
    }

    @Override
    @Transactional
    public EntitlementView activateTalentTrial(Integer callerPartnerId,
                                               boolean renewalTermsAccepted,
                                               String termsVersion) {
        Partner root = resolvePurchasingRoot(callerPartnerId);
        assertProfessionalOrAbove(root);
        assertTalentTermsAccepted(renewalTermsAccepted, termsVersion);

        FlexibleAddonSubscription existing = repository
                .findByRootPartnerIdAndAddonCode(root.getId(), FlexibleAddonCode.TALENT_NETWORK)
                .orElse(null);
        if (existing != null) {
            if (isEffective(existing, LocalDateTime.now())) {
                return toView(root, FlexibleAddonCode.TALENT_NETWORK, existing);
            }
            throw new BusinessException("The 12-month Talent trial has already been used. Please renew the add-on.");
        }

        FlexibleAddonSubscription created = startTalentTrial(
                root.getId(), Source.SELF_SERVE, renewalTermsAccepted, termsVersion);
        return toView(root, FlexibleAddonCode.TALENT_NETWORK, repository.save(created));
    }

    @Override
    @Transactional
    public EntitlementView cancelAtPeriodEnd(Integer callerPartnerId, FlexibleAddonCode code) {
        Partner root = resolvePurchasingRoot(callerPartnerId);
        if (includedByPlan(root, code)) {
            throw new BusinessException(code.displayName() + " is included in the current plan and cannot be cancelled separately.");
        }
        FlexibleAddonSubscription entity = repository
                .findByRootPartnerIdAndAddonCode(root.getId(), code)
                .orElseThrow(() -> new ResourceNotFoundException("Addon subscription not found: " + code.name()));
        entity.setCancelAtPeriodEnd(true);
        if (!isEffective(entity, LocalDateTime.now())) entity.setStatus(Status.CANCELLED);
        return toView(root, code, repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Set<Integer> entitledRootIds(FlexibleAddonCode code) {
        // Add-on kèm gói (Hyper/Enterprise) không có dòng subscription, nên không suy được từ bảng này.
        if (code == FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN) {
            throw new IllegalArgumentException("entitledRootIds does not support plan-included add-on " + code);
        }
        LocalDateTime now = LocalDateTime.now();
        List<Integer> candidates = repository.findByAddonCodeAndStatusIn(code, List.of(Status.TRIALING, Status.ACTIVE))
                .stream().filter(entity -> isEffective(entity, now))
                .map(FlexibleAddonSubscription::getRootPartnerId).distinct().toList();
        if (candidates.isEmpty()) return java.util.Set.of();
        return partnerRepository.findAllById(candidates).stream()
                .filter(this::hasActivePaidPlan)
                .map(Partner::getId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasEntitlement(Integer callerPartnerId, FlexibleAddonCode code) {
        Partner root = resolveRoot(callerPartnerId);
        if (!hasActivePaidPlan(root)) return false;
        if (includedByPlan(root, code)) return true;
        return repository.findByRootPartnerIdAndAddonCode(root.getId(), code)
                .map(entity -> isEffective(entity, LocalDateTime.now()))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertEntitled(Integer callerPartnerId, FlexibleAddonCode code) {
        if (!hasEntitlement(callerPartnerId, code)) {
            throw new BusinessException(code.displayName()
                    + " is not active. Open Subscription to start the trial or renew this add-on.");
        }
    }

    @Override
    public void assertTalentTermsAccepted(boolean accepted, String termsVersion) {
        if (!accepted) {
            throw new BusinessException("You must accept the Talent renewal pricing before starting the trial.");
        }
        if (!TALENT_TERMS_VERSION.equals(termsVersion)) {
            throw new BusinessException("The Talent renewal terms are missing or out of date. Please review them again.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void assertPaidCheckoutAllowed(Partner partner, FlexibleAddonCode code) {
        if (partner.getParentId() != null) {
            throw new BusinessException("Only the root Center can purchase add-ons.");
        }
        if (partner.getType() != PartnerType.CENTER && partner.getType() != PartnerType.COMPLEX) {
            throw new BusinessException("Only Center or Complex accounts can purchase add-ons.");
        }
        assertProfessionalOrAbove(partner);
        if (includedByPlan(partner, code)) {
            throw new BusinessException(code.displayName() + " is already included in the current plan.");
        }

        if (code == FlexibleAddonCode.TALENT_NETWORK) {
            FlexibleAddonSubscription current = repository
                    .findByRootPartnerIdAndAddonCode(partner.getId(), code).orElse(null);
            if (current == null) {
                throw new BusinessException("Start the free 12-month Talent trial before purchasing a renewal.");
            }
            if (current.getStatus() == Status.TRIALING && isEffective(current, LocalDateTime.now())) {
                throw new BusinessException("The Talent trial is still active; no renewal payment is due yet.");
            }
        }
    }

    @Override
    @Transactional
    public void fulfillPaidAddon(InvoiceSubscription invoice) {
        FlexibleAddonCode code = FlexibleAddonCode.parse(invoice.getAddonCode());
        activatePaid(invoice.getPartnerId(), code, 1, Source.SELF_SERVE);
    }

    @Override
    @Transactional
    public void fulfillBundledAddons(Integer rootPartnerId,
                                     Collection<FlexibleAddonCode> codes,
                                     int paidMonths,
                                     boolean talentTermsAccepted,
                                     String termsVersion) {
        if (codes == null || codes.isEmpty()) return;
        for (FlexibleAddonCode code : new LinkedHashSet<>(codes)) {
            if (code == FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN) {
                activatePaid(rootPartnerId, code, paidMonths, Source.BUNDLED);
                continue;
            }
            if (code == FlexibleAddonCode.TALENT_NETWORK) {
                Optional<FlexibleAddonSubscription> existing = repository
                        .findByRootPartnerIdAndAddonCode(rootPartnerId, code);
                if (existing.isEmpty()) {
                    assertTalentTermsAccepted(talentTermsAccepted, termsVersion);
                    repository.save(startTalentTrial(
                            rootPartnerId, Source.BUNDLED, true, termsVersion));
                }
            }
        }
    }

    private void activatePaid(Integer rootPartnerId,
                              FlexibleAddonCode code,
                              int months,
                              Source source) {
        LocalDateTime now = LocalDateTime.now();
        FlexibleAddonSubscription entity = repository
                .findByRootPartnerIdAndAddonCode(rootPartnerId, code)
                .orElseGet(() -> FlexibleAddonSubscription.builder()
                        .rootPartnerId(rootPartnerId)
                        .addonCode(code)
                        .startedAt(now)
                        .createdAt(now)
                        .build());
        LocalDateTime base = entity.getCurrentPeriodEnd() != null
                && entity.getCurrentPeriodEnd().isAfter(now)
                ? entity.getCurrentPeriodEnd() : now;
        entity.setStatus(Status.ACTIVE);
        entity.setSource(source);
        entity.setCurrentPeriodEnd(base.plusMonths(Math.max(1, months)));
        entity.setCancelAtPeriodEnd(false);
        entity.setUpdatedAt(now);
        repository.save(entity);

        // §9.1: add-on Website vừa bật thì trang public phải lên NGAY, không đợi TTL 60 giây
        // của ISR. Không có bước này, khách vừa trả tiền vẫn thấy trang "tạm ngưng" cả một
        // phút và tưởng thanh toán thất bại.
        //
        // WHY chỉ WEBSITE_CUSTOM_DOMAIN: Talent và AI Suite không đổi gì trên trang public,
        // gọi webhook cho chúng là xả cache vô cớ.
        //
        // Hết hạn thì vẫn dựa TTL 60 giây: hết hạn là sự kiện theo THỜI GIAN, không có ai
        // bấm gì để mà bắt sự kiện. Lệch tối đa một phút theo chiều "còn hiện" là chấp nhận
        // được; ngược lại API đã chặn ngay từ giây đầu (PublicWebsitePolicy).
        if (code == FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN) {
            revalidationService.invalidateByPartnerId(rootPartnerId);
        }
    }

    private FlexibleAddonSubscription startTalentTrial(Integer rootPartnerId,
                                                        Source source,
                                                        boolean accepted,
                                                        String termsVersion) {
        LocalDateTime now = LocalDateTime.now();
        return FlexibleAddonSubscription.builder()
                .rootPartnerId(rootPartnerId)
                .addonCode(FlexibleAddonCode.TALENT_NETWORK)
                .status(Status.TRIALING)
                .source(source)
                .startedAt(now)
                .trialEndsAt(now.plusMonths(FlexibleAddonCode.TALENT_NETWORK.trialMonths()))
                .currentPeriodEnd(now.plusMonths(FlexibleAddonCode.TALENT_NETWORK.trialMonths()))
                .renewalTermsAccepted(accepted)
                .renewalTermsAcceptedAt(accepted ? now : null)
                .termsVersion(termsVersion)
                .cancelAtPeriodEnd(false)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private Partner resolveRoot(Integer callerPartnerId) {
        Partner caller = partnerRepository.findById(callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + callerPartnerId));
        if (caller.getParentId() == null) return caller;
        return partnerRepository.findById(caller.getParentId())
                .orElseThrow(() -> new ResourceNotFoundException("Root partner not found: " + caller.getParentId()));
    }

    private Partner resolvePurchasingRoot(Integer callerPartnerId) {
        Partner caller = partnerRepository.findById(callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + callerPartnerId));
        if (caller.getParentId() != null) {
            throw new BusinessException("Only the root Center can manage add-on billing.");
        }
        if (caller.getType() != PartnerType.CENTER && caller.getType() != PartnerType.COMPLEX) {
            throw new BusinessException("Only Center or Complex accounts can manage add-ons.");
        }
        return caller;
    }

    private void assertProfessionalOrAbove(Partner root) {
        if (!hasActivePaidPlan(root)) {
            throw new BusinessException("Upgrade to Professional before activating add-ons.");
        }
    }

    private boolean hasActivePaidPlan(Partner root) {
        PlanType type = PlanType.fromDisplayName(root.getPlanName());
        if (Boolean.TRUE.equals(root.getIsTrial()) || type == PlanType.TRIAL) return false;
        if (type == PlanType.HYPER_LICENSE || type == PlanType.ENTERPRISE) return true;
        return root.getSubscriptionExpiry() == null
                || root.getSubscriptionExpiry().isAfter(LocalDateTime.now());
    }

    private boolean includedByPlan(Partner root, FlexibleAddonCode code) {
        if (code != FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN) return false;
        PlanType type = PlanType.fromDisplayName(root.getPlanName());
        return type == PlanType.HYPER_LICENSE || type == PlanType.ENTERPRISE;
    }

    private boolean isEffective(FlexibleAddonSubscription entity, LocalDateTime now) {
        if (entity.getStatus() != Status.TRIALING && entity.getStatus() != Status.ACTIVE) return false;
        LocalDateTime end = entity.getStatus() == Status.TRIALING
                ? entity.getTrialEndsAt() : entity.getCurrentPeriodEnd();
        return end == null || end.isAfter(now);
    }

    private EntitlementView toView(Partner root,
                                   FlexibleAddonCode code,
                                   FlexibleAddonSubscription entity) {
        boolean paidPlanActive = hasActivePaidPlan(root);
        boolean included = paidPlanActive && includedByPlan(root, code);
        boolean entitled = paidPlanActive
                && (included || (entity != null && isEffective(entity, LocalDateTime.now())));
        String status = included ? "INCLUDED"
                : entity == null ? "NOT_ACTIVE"
                : isEffective(entity, LocalDateTime.now()) ? entity.getStatus().name() : "EXPIRED";
        return new EntitlementView(
                code.name(), code.displayName(), entitled, included, status,
                entity != null && entity.getSource() != null ? entity.getSource().name() : null,
                entity != null ? entity.getStartedAt() : null,
                entity != null ? entity.getTrialEndsAt() : null,
                entity != null ? entity.getCurrentPeriodEnd() : null,
                entity != null && Boolean.TRUE.equals(entity.getCancelAtPeriodEnd()),
                entity != null && Boolean.TRUE.equals(entity.getRenewalTermsAccepted()),
                entity != null ? entity.getTermsVersion() : null,
                code.monthlyPriceVnd(), code.monthlyPriceUsdCents(), RENEWAL_MODE);
    }

    private List<String> featuresFor(FlexibleAddonCode code) {
        return switch (code) {
            case WEBSITE_CUSTOM_DOMAIN -> List.of(
                    "Branded website", "Custom domain", "Managed SSL and publishing");
            case TALENT_NETWORK -> List.of(
                    "Job posting", "Applicant pipeline", "Interview management");
        };
    }
}
