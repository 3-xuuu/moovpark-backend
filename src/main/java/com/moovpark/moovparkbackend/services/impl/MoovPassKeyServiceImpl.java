package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * MoovPassKeyService — Partner-side key management.
 * Center-awareness: CENTER sees keys of all children partners.
 * PARTNER sees only own keys.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassKeyServiceImpl implements MoovPassKeyService {

    private static final int MAX_KEY_RETRIES = 10;

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final QRCodeService qrCodeService;
    private final CenterKeyConfigRepository keyConfigRepository;

    // ──────────────────── List Keys (Center-aware) ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<KeySummary> listKeys(Integer partnerId) {
        var partner = findPartner(partnerId);
        var keys = loadKeysByCenterAwareness(partner);
        return keys.stream().map(this::toKeySummary).toList();
    }

    // ──────────────────── Generate Form Data ────────────────────

    @Override
    @Transactional(readOnly = true)
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        var partner = findPartner(partnerId);
        Integer centerId = partner.resolveCenterId();

        // partnerId = rootTenantId sau V20260514. Pool student cua root.
        var students = studentRepository.findByRootTenantId(partnerId);
        var parents = parentRepository.findByPartnerId(partnerId);
        var classes = classRepository.findByPartnerId(partnerId);

        var users = new ArrayList<UserSelection>();
        students.forEach(s -> users.add(new UserSelection("stu-" + s.getId(), s.getFullName() + " (Student)")));
        parents.forEach(p -> users.add(new UserSelection("par-" + p.getId(), p.getFullName() + " (Parent)")));

        var classSelections = classes.stream()
                .map(c -> new ClassSelection(c.getId(), c.getClassName()))
                .toList();

        var availableTypes = resolveAvailablePassTypes(partner);
        var configs = new ArrayList<PassTypeConfig>();
        
        if (centerId != null) {
            for (int type : availableTypes) {
                keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, type)
                    .ifPresent(cfg -> {
                        Integer defQ = switch(type) {
                            case 1 -> cfg.getDefaultUsageCount();
                            case 2 -> 1; // Day pass is 1 use/day by default?
                            case 3 -> cfg.getDefaultSessions();
                            default -> 1;
                        };
                        Integer defD = switch(type) {
                            case 1 -> 1;
                            case 2 -> cfg.getDurationDays();
                            case 3 -> 180;
                            default -> 30;
                        };
                        configs.add(new PassTypeConfig(type, defQ, defD));
                    });
            }
        }

        return new GenerateFormData(users, classSelections, availableTypes, configs);
    }

    // ──────────────────── Generate Keys ────────────────────

    /**
     * Story:
     * 1. Parse userId → studentId / parentId
     * 2. Determine batch count (EntryPass = batch, ClassPass = single)
     * 3. For each key: generate unique code → generate QR → persist
     */
    @Override
    @Transactional
    public GenerateResult generateKeys(GenerateMoovPassRequest request, Integer partnerId) {
        var partner = findPartner(partnerId);
        var parsed = parseUserId(request.userId());

        // WHY: Business rule — SystemAdmin phải cấu hình giá cho center trước.
        // Nếu chưa có active CenterKeyConfig cho center + passType → chặn tạo key.
        guardKeyConfigExists(partner, request.passCategory());

        guardClassPassRequirements(request, parsed);

        int count = (request.passCategory() == 1 || request.passCategory() == 2)
                ? Math.max(1, request.numberOfKeys())
                : 1;

        var createdKeys = new ArrayList<CreatedKey>();
        for (int i = 0; i < count; i++) {
            var key = buildAndSaveKey(request, partner, parsed);
            createdKeys.add(new CreatedKey(key.getId(), key.getKeyCode()));
        }

        log.info("Generated {} MoovPass keys for partner={}", count, partnerId);
        return new GenerateResult(count, createdKeys);
    }

    // ──────────────────── Print ────────────────────

    @Override
    @Transactional(readOnly = true)
    public PrintKeyData getPrintKey(Integer keyId, Integer partnerId) {
        var key = keyRepository.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("Key not found."));
        return toPrintKeyData(key);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrintKeyData> getPrintKeys(List<Integer> keyIds, Integer partnerId) {
        return keyRepository.findByIdIn(keyIds)
                .stream()
                .map(this::toPrintKeyData)
                .toList();
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
    }

    /**
     * WHY: Center-awareness — CENTER sees keys of all children + self.
     * PARTNER sees only own keys.
     */
    private List<MoovPassKey> loadKeysByCenterAwareness(Partner partner) {
        // WHY: Sử dụng findWithDetailsByPartnerId đã được cập nhật logic Cha-Con
        return keyRepository.findWithDetailsByPartnerId(partner.getId());
    }

    private record ParsedUserId(Integer studentId, Integer parentId) {}

    private ParsedUserId parseUserId(String userId) {
        if (userId == null || userId.isBlank()) return new ParsedUserId(null, null);

        String[] parts = userId.split("-");
        if (parts.length != 2) throw new BusinessException("Invalid user ID format.");

        int actualId = Integer.parseInt(parts[1]);
        return switch (parts[0]) {
            case "stu" -> new ParsedUserId(actualId, null);
            case "par" -> new ParsedUserId(null, actualId);
            default -> throw new BusinessException("Invalid user ID prefix: " + parts[0]);
        };
    }

    private void guardClassPassRequirements(GenerateMoovPassRequest request, ParsedUserId parsed) {
        if (request.passCategory() == 3) { // Only Session Pass requires specific assignment
            if (parsed.studentId() == null && parsed.parentId() == null) {
                throw new BusinessException("Session Pass requires selecting a student or parent.");
            }
            if (request.classId() == null) {
                throw new BusinessException("Session Pass requires selecting a class.");
            }
        }
    }

    /**
     * WHY: Chặn tạo key nếu SystemAdmin chưa cấu hình giá cho center.
     * Logic: partner.resolveCenterId() → tìm CENTER id → check active config.
     * passCategory 1 (Entry) → passType 1. passCategory 2 (Class) → passType 2 hoặc 3.
     */
    private void guardKeyConfigExists(Partner partner, int requestedType) {
        Integer centerId = partner.resolveCenterId();
        if (centerId == null) {
            throw new BusinessException(
                    "Cannot generate key: Partner is not associated with any Center or Complex. "
                    + "Please contact System Admin.");
        }

        boolean hasConfig = keyConfigRepository
                .existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, requestedType);

        if (!hasConfig) {
            String passTypeName = switch (requestedType) {
                case 1 -> "Entry Pass";
                case 2 -> "Day Pass";
                case 3 -> "Session Pass";
                default -> "Unknown Pass";
            };
            throw new BusinessException(
                    "Cannot generate " + passTypeName + " key: System Admin has not configured "
                    + "pricing for this ecosystem yet. Please contact your administrator.");
        }
    }

    /**
     * WHY: Trả về danh sách pass types đã được cấu hình giá cho center này.
     * Frontend dùng để disable/hide pass type chưa có config.
     */
    private List<Integer> resolveAvailablePassTypes(Partner partner) {
        Integer centerId = partner.resolveCenterId();
        if (centerId == null) return List.of();

        var available = new ArrayList<Integer>();
        if (keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 1)) {
            available.add(1); // Entry Pass
        }
        if (keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 2)) {
            available.add(2); // Day Pass
        }
        if (keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 3)) {
            available.add(3); // Session Pass
        }
        return available;
    }

    private MoovPassKey buildAndSaveKey(GenerateMoovPassRequest request, Partner partner, ParsedUserId parsed) {
        String keyCode = generateUniqueKeyCode();
        String qrData = qrCodeService.generateQrCode(keyCode);

        int technicalPassType = request.passCategory();
        int dbPassCategory = (technicalPassType == 1) ? 1 : 2;

        Integer centerId = partner.resolveCenterId();
        var configOpt = keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, technicalPassType);

        // WHY: Business rule:
        //  • Entry (1)   → 1 lượt quét duy nhất, shelf-life 30 ngày (handle ở MoovPassKey.isTimeExpired).
        //                   Không cần usage window → duration = 0.
        //  • Day (2)     → quét không giới hạn trong 24h kể từ firstScan, shelf-life 30 ngày.
        //                   sessions giữ = 1 để DTO hiển thị, không decrement khi check-in.
        //  • Session (3) → admin nhập đúng số buổi khóa học, không shelf-life, không window.
        int duration;
        int sessions;
        switch (technicalPassType) {
            case 1 -> {
                duration = 0;
                sessions = 1;
            }
            case 2 -> {
                duration = configOpt.map(c -> c.getDurationDays() != null ? c.getDurationDays() : 1).orElse(1);
                sessions = 1;
            }
            case 3 -> {
                duration = 0;
                sessions = request.quantity() > 0
                        ? request.quantity()
                        : configOpt.map(c -> c.getDefaultSessions() != null ? c.getDefaultSessions() : 10).orElse(10);
            }
            default -> throw new BusinessException("Unsupported pass type: " + technicalPassType);
        }

        var key = MoovPassKey.builder()
                .partnerId(partner.getId())
                .classId(dbPassCategory == 2 ? request.classId() : null)
                .studentId(parsed.studentId())
                .parentId(parsed.parentId())
                .passCategory(dbPassCategory)
                .passType(technicalPassType)
                .durationDays(duration)
                .totalSessions(sessions)
                .remainingSessions(sessions)
                .keyCode(keyCode)
                .qrCodeData(qrData)
                .generatedAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7))
                .build();

        return keyRepository.save(key);
    }

    /**
     * WHY: 10-char unique key with retry — matches legacy .NET GenerateUniqueKeyAsync().
     * UUID "N" format → first 10 chars. Retry up to MAX_KEY_RETRIES to avoid collision.
     */
    private String generateUniqueKeyCode() {
        for (int i = 0; i < MAX_KEY_RETRIES; i++) {
            String candidate = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
            if (!keyRepository.existsByKeyCode(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException("Failed to generate a unique key after %d retries.".formatted(MAX_KEY_RETRIES));
    }

    private KeySummary toKeySummary(MoovPassKey k) {
        return new KeySummary(
                k.getId(),
                k.getParentId(),
                k.getStudentId(),
                k.getPartner() != null ? k.getPartner().resolveCenterId() : null,
                k.getClassId(),
                null, // partnerMoovPassId is merged into partnerId
                k.getPartnerId(),
                k.getKeyCode(),
                k.getGeneratedAt(),
                k.getFirstScanAt(),
                k.computeStatus(),
                k.getLastScannedStaffName(),
                k.getPassCategory(),
                k.getPassType(),
                k.getTotalSessions(),
                k.getRemainingSessions(),
                k.getStudent() != null ? k.getStudent().getFullName() : null,
                k.getParent() != null ? k.getParent().getFullName() : null,
                k.getClassEntity() != null ? k.getClassEntity().getClassName() : null
        );
    }

    private PrintKeyData toPrintKeyData(MoovPassKey k) {
        return new PrintKeyData(
                k.getId(),
                k.getKeyCode(),
                k.getQrCodeData(),
                k.getGeneratedAt(),
                k.getPassCategory(),
                k.getPassType(),
                k.getTotalSessions(),
                k.getRemainingSessions(),
                k.getDurationDays(),
                k.getStudent() != null ? k.getStudent().getFullName() : null,
                k.getParent() != null ? k.getParent().getFullName() : null,
                k.getClassEntity() != null ? k.getClassEntity().getClassName() : null,
                k.getPartner() != null ? k.getPartner().getName() : null
        );
    }
}
