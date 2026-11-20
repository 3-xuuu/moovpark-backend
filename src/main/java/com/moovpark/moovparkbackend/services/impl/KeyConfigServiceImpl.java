package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest;
import com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.KeyConfigService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * KeyConfigServiceImpl — business logic cho Key Config CRUD + versioning.
 *
 * WHY: Port 1:1 từ .NET ManagementKeyConfig controller.
 * Pattern "close old + create new" giữ nguyên — audit trail pricing changes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KeyConfigServiceImpl implements KeyConfigService {

    private final CenterKeyConfigRepository configRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final RevalidationService revalidationService;
    private final com.moovpark.moovparkbackend.services.PassTypePolicy passTypePolicy;

    // ──────────────────── List ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<KeyConfigSummary> listAllConfigs() {
        List<CenterKeyConfig> configs = configRepository.findAllWithCenter();

        return configs.stream().map(this::toSummary).toList();
    }

    // ──────────────────── Get Single ────────────────────

    @Override
    @Transactional(readOnly = true)
    public KeyConfigSummary getConfig(Integer id) {
        CenterKeyConfig config = configRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Key config not found: #" + id));
        return toSummary(config);
    }

    // ──────────────────── Save (Create or Update) ────────────────────

    @Override
    @Transactional
    public KeyConfigSummary saveConfig(SaveKeyConfigRequest req) {

        if (req.centerId() == null || req.centerId() <= 0) {
            throw new BusinessException("Please select a center");
        }
        Partner partner = partnerRepository.findById(req.centerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: #" + req.centerId()));
        // The country of the center owns the currency. Trusting the request let the web form's SGD
        // default save a Vietnamese center as SGD; every later counter sale then contradicted the guard.
        String currency = normalizeCurrency(CurrencyResolver.fromCountry(partner.getCountry()));
        if (req.passType() < 1 || req.passType() > 3) {
            throw new BusinessException("Invalid pass type. Allowed: 1 (Entry), 2 (Day), 3 (Session)");
        }
        // §11.8: vé vào cổng / vé ngày chỉ đặt giá được cho tổ hợp (COMPLEX).
        passTypePolicy.assertAllowed(partner, req.passType());

        // WHY: Validate & auto-calculate price theo loại pass — port từ .NET switch logic.
        BigDecimal calculatedPrice;
        switch (req.passType()) {
            case 1 -> { // Entry Pass
                validatePositive(req.defaultUsageCount(), "Usage count");
                validatePositiveDecimal(req.pricePerEntry(), "Price per entry");
                calculatedPrice = req.pricePerEntry().multiply(BigDecimal.valueOf(req.defaultUsageCount()));
            }
            case 2 -> { // Day Pass
                validatePositive(req.durationDays(), "Duration days");
                validatePositiveDecimal(req.pricePerDay(), "Price per day");
                calculatedPrice = req.pricePerDay().multiply(BigDecimal.valueOf(req.durationDays()));
            }
            case 3 -> { // Session Pass
                validatePositive(req.defaultSessions(), "Default sessions");
                validatePositiveDecimal(req.pricePerSession(), "Price per session");
                calculatedPrice = req.pricePerSession().multiply(BigDecimal.valueOf(req.defaultSessions()));
            }
            default -> throw new BusinessException("Invalid pass type");
        }

        LocalDateTime now = LocalDateTime.now();

        CenterKeyConfig saved;

        // Track xem co can re-translate marketing content khong.
        // WHY: Pattern "close old + create new" tao row moi moi lan update → neu marketing
        //      copy KHONG doi (user chi sua price), copy i18n cu sang row moi de tiet kiem
        //      Azure quota va dam bao FE khong bi flicker null trong khi cho fanout.
        boolean featuresChanged;
        boolean marketingNameChanged;
        Map<String, String> reusedFeaturesI18n = null;
        Map<String, String> reusedNameI18n = null;

        if (req.id() == null || req.id() == 0) {
            // ──── CREATE NEW ────

            // WHY: Business rule — chỉ 1 active config per center+passType.
            if (configRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(req.centerId(), req.passType())) {
                throw new BusinessException(
                        "An active configuration already exists for this center and pass type. " +
                                "Disable the existing one first, or use update.");
            }

            saved = buildConfig(req, calculatedPrice, currency, now);
            configRepository.save(saved);

            // Tao moi → moi noi dung deu can dich (neu non-blank).
            featuresChanged = isNotBlank(req.marketingFeatures());
            marketingNameChanged = isNotBlank(req.marketingName());

            log.info("KeyConfig created: center#{}, passType={}, price={} {}",
                    req.centerId(), req.passType(), calculatedPrice, currency);

        } else {
            // ──── UPDATE = CLOSE OLD + CREATE NEW ────

            CenterKeyConfig oldConfig = configRepository.findByIdAndEffectiveToIsNull(req.id())
                    .orElseThrow(() -> new BusinessException("Active config not found for update: #" + req.id()));

            // Check duplicate nếu đổi center hoặc passType
            if (!oldConfig.getCenterId().equals(req.centerId()) || oldConfig.getPassType() != req.passType()) {
                if (configRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNullAndIdNot(
                        req.centerId(), req.passType(), req.id())) {
                    throw new BusinessException(
                            "Another active configuration already exists for this center and pass type.");
                }
            }

            // Diff marketing content TRUOC khi close oldConfig — sau close oldConfig
            // van con reference trong heap, nhung doc tu DB co the loi (managed entity).
            featuresChanged = !equalsTrimmed(oldConfig.getMarketingFeatures(), req.marketingFeatures());
            marketingNameChanged = !equalsTrimmed(oldConfig.getMarketingName(), req.marketingName());

            // Neu khong doi → reuse i18n cu cho row moi (avoid re-translate).
            if (!featuresChanged) reusedFeaturesI18n = oldConfig.getMarketingFeaturesI18n();
            if (!marketingNameChanged) reusedNameI18n = oldConfig.getMarketingNameI18n();

            // Close old
            oldConfig.setEffectiveTo(now);
            configRepository.save(oldConfig);

            // Create new version (may be set i18n reuse below truoc khi save)
            saved = buildConfig(req, calculatedPrice, currency, now);
            if (reusedFeaturesI18n != null) saved.setMarketingFeaturesI18n(reusedFeaturesI18n);
            if (reusedNameI18n != null) saved.setMarketingNameI18n(reusedNameI18n);
            configRepository.save(saved);

            log.info("KeyConfig updated: old#{} closed, new#{} created. center#{}, passType={}, price={} {}",
                    oldConfig.getId(), saved.getId(), req.centerId(), req.passType(), calculatedPrice, currency);
        }

        // ──── Auto-translate fanout ────
        // WHY publish SAU configRepository.save(saved)?
        //   → Listener AFTER_COMMIT findById(saved.getId()) — id phai persisted truoc commit.
        //   → Neu publish truoc save → listener load entity null → silent fail.
        String srcLang = resolveSourceLang(saved.getCenterId());
        if (featuresChanged) {
            publishTranslate(saved.getId(), "marketingFeatures", saved.getMarketingFeatures(), srcLang, saved.getCenterId());
        }
        if (marketingNameChanged) {
            publishTranslate(saved.getId(), "marketingName", saved.getMarketingName(), srcLang, saved.getCenterId());
        }

        // Tickets hien tren PublicTenantResponse.tickets → invalidate cache cua tenant root.
        revalidationService.invalidateByPartnerId(saved.getCenterId());
        return toSummary(saved);
    }

    /**
     * Resolve sourceLang tu Partner (center) → fallback null → listener tu xu ly DEFAULT="vi".
     * WHY: KeyConfig khong co sourceLang rieng — quan ly tap trung o Partner level.
     */
    private String resolveSourceLang(Integer centerId) {
        if (centerId == null) return null;
        return partnerRepository.findById(centerId).map(Partner::getSourceLang).orElse(null);
    }

    /**
     * Publish event de TranslationListener fanout dich + upsert review row.
     * No-op khi text blank → listener cung skip, double-guard de log sach.
     */
    private void publishTranslate(Integer configId, String field, String text, String sourceLang, Integer centerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "center_key_config", configId, field, text, sourceLang, centerId));
    }

    private static boolean equalsTrimmed(String a, String b) {
        String x = a == null ? "" : a.trim();
        String y = b == null ? "" : b.trim();
        return x.equals(y);
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }

    // ──────────────────── Disable (Soft Delete) ────────────────────

    @Override
    @Transactional
    public KeyConfigSummary rotateConfig(Integer id) {
        CenterKeyConfig current = configRepository.findByIdAndEffectiveToIsNull(id)
                .orElseThrow(() -> new BusinessException("Active config not found for rotation: #" + id));
        SaveKeyConfigRequest request = new SaveKeyConfigRequest(
                current.getId(), current.getCenterId(), current.getPartnerId(), current.getPassType(),
                current.getCurrencyCode(), current.getDefaultUsageCount(), current.getPricePerEntry(),
                current.getDurationDays(), current.getPricePerDay(), current.getDefaultSessions(),
                current.getPricePerSession(), current.getMarketingFeatures(), current.getMarketingName());
        return saveConfig(request);
    }

    @Override
    @Transactional
    public void disableConfig(Integer id) {
        CenterKeyConfig config = configRepository.findByIdAndEffectiveToIsNull(id)
                .orElseThrow(() -> new BusinessException("Config not found or already disabled: #" + id));

        config.setEffectiveTo(LocalDateTime.now());
        configRepository.save(config);

        log.info("KeyConfig #{} disabled (center#{}, passType={})",
                id, config.getCenterId(), config.getPassType());
        revalidationService.invalidateByPartnerId(config.getCenterId());
    }

    // ──────────────────── Price History ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<KeyConfigHistory> getPriceHistory(Integer centerId, int passType) {
        return configRepository.findHistoryByCenterIdAndPassType(centerId, passType)
                .stream()
                .map(c -> new KeyConfigHistory(
                        c.getId(),
                        c.getPassType(),
                        c.getPrice(),
                        c.getCurrencyCode(),
                        c.getEffectiveFrom() != null ? c.getEffectiveFrom().toString() : "",
                        c.getEffectiveTo() != null ? c.getEffectiveTo().toString() : null,
                        c.isActive(),
                        c.getDefaultUsageCount(),
                        c.getPricePerEntry(),
                        c.getDurationDays(),
                        c.getDefaultSessions(),
                        c.getPricePerSession(),
                        c.getMarketingFeatures(),
                        c.getMarketingName()
                ))
                .toList();
    }

    // ──────────────────── Overview ────────────────────

    @Override
    @Transactional(readOnly = true)
    public KeyConfigOverview getOverview() {
        long total = configRepository.count();
        long active = configRepository.countByEffectiveToIsNull();

        // WHY: Count active configs by passType — dùng cho KPI cards.
        List<CenterKeyConfig> activeConfigs = configRepository.findByEffectiveToIsNull();
        long entry = activeConfigs.stream().filter(c -> c.getPassType() == 1).count();
        long day = activeConfigs.stream().filter(c -> c.getPassType() == 2).count();
        long session = activeConfigs.stream().filter(c -> c.getPassType() == 3).count();

        return new KeyConfigOverview(total, active, entry, day, session);
    }

    @Override
    @Transactional(readOnly = true)
    public List<KeyConfigSummary> listByPartnerId(Integer partnerId) {
        return configRepository.findByPartnerIdAndEffectiveToIsNull(partnerId)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    // ──────────────────── Helpers ────────────────────

    private CenterKeyConfig buildConfig(SaveKeyConfigRequest req, BigDecimal calculatedPrice,
                                        String currency, LocalDateTime effectiveFrom) {
        return CenterKeyConfig.builder()
                .centerId(req.centerId())
                .partnerId(req.partnerId())
                .passType(req.passType())
                .price(calculatedPrice)
                .currencyCode(currency)
                // Entry Pass fields (null for non-entry types)
                .defaultUsageCount(req.passType() == 1 ? req.defaultUsageCount() : null)
                .pricePerEntry(req.passType() == 1 ? req.pricePerEntry() : null)
                // Day Pass fields
                .durationDays(req.passType() == 2 ? req.durationDays() : null)
                .pricePerDay(req.passType() == 2 ? req.pricePerDay() : null)
                // Session Pass fields
                .defaultSessions(req.passType() == 3 ? req.defaultSessions() : null)
                .pricePerSession(req.passType() == 3 ? req.pricePerSession() : null)
                .marketingFeatures(req.marketingFeatures())
                .marketingName(req.marketingName())
                .effectiveFrom(effectiveFrom)
                .effectiveTo(null) // Active
                .build();
    }

    private KeyConfigSummary toSummary(CenterKeyConfig c) {
        String centerName = "";
        if (c.getCenter() != null) {
            centerName = c.getCenter().getName() != null ? c.getCenter().getName() : "";
        } else if (c.getCenterId() != null) {
            // WHY: Fallback khi EntityGraph không loaded (e.g., sau save).
            centerName = partnerRepository.findById(c.getCenterId())
                    .map(p -> p.getName() != null ? p.getName() : "")
                    .orElse("");
        }

        return new KeyConfigSummary(
                c.getId(),
                c.getCenterId(),
                centerName,
                c.getPassType(),
                c.getPassTypeName(),
                c.getPrice(),
                c.getCurrencyCode(),
                c.getDefaultUsageCount(),
                c.getPricePerEntry(),
                c.getDurationDays(),
                c.getPricePerDay(),
                c.getDefaultSessions(),
                c.getPricePerSession(),
                c.getEffectiveFrom() != null ? c.getEffectiveFrom().toString() : "",
                c.getEffectiveTo() != null ? c.getEffectiveTo().toString() : null,
                c.isActive(),
                c.getMarketingFeatures(),
                c.getMarketingName()
        );
    }

    private String normalizeCurrency(String code) {
        String normalized = code == null ? null : CurrencyResolver.snapshotCode(code.trim());
        if (normalized == null || normalized.isBlank()) {
            throw new BusinessException("KEY_CONFIG_CURRENCY_REQUIRED",
                    "Select a supported currency for the pass price before saving.");
        }
        if (!CurrencyResolver.SUPPORTED_CURRENCIES.contains(normalized)) {
            throw new BusinessException("KEY_CONFIG_CURRENCY_REQUIRED",
                    "Unsupported currency for the pass price: " + normalized);
        }
        return normalized;
    }

    private void validatePositive(Integer value, String fieldName) {
        if (value == null || value <= 0) {
            throw new BusinessException(fieldName + " must be greater than 0");
        }
    }

    private void validatePositiveDecimal(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(fieldName + " must be greater than 0");
        }
    }
}
