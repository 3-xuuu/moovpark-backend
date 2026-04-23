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
        var scopePartnerIds = resolveScopePartnerIds(partner);

        var users = buildUserSelections(scopePartnerIds);
        var classes = classRepository.findByPartnerIdIn(scopePartnerIds)
                .stream()
                .map(c -> new ClassSelection(c.getId(), c.getClassName()))
                .toList();

        return new GenerateFormData(users, classes, resolveAvailablePassTypes(partner));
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

        int count = (request.passCategory() == 1)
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
        if (partner.isCenter() || partner.isComplex()) {
            var allIds = resolveScopePartnerIds(partner);
            return keyRepository.findWithDetailsByPartnerIds(allIds);
        }
        return keyRepository.findWithDetailsByPartnerId(partner.getId());
    }

    private List<Integer> resolveScopePartnerIds(Partner partner) {
        if (partner.isCenter() || partner.isComplex()) {
            var childIds = partnerRepository.findIdsByParentId(partner.getId());
            var allIds = new ArrayList<>(childIds);
            allIds.add(partner.getId());
            return allIds;
        }
        return List.of(partner.getId());
    }

    private List<UserSelection> buildUserSelections(List<Integer> partnerIds) {
        var users = new ArrayList<UserSelection>();

        for (var partnerId : partnerIds) {
            studentRepository.findByPartnerId(partnerId)
                    .forEach(s -> users.add(new UserSelection("stu-" + s.getId(), s.getFullName() + " (Student)")));
            parentRepository.findByPartnerId(partnerId)
                    .forEach(p -> users.add(new UserSelection("par-" + p.getId(), p.getFullName() + " (Parent)")));
        }
        return users;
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
        if (request.passCategory() == 2) {
            if (parsed.studentId() == null && parsed.parentId() == null) {
                throw new BusinessException("Class Pass requires selecting a student or parent.");
            }
            if (request.classId() == null) {
                throw new BusinessException("Class Pass requires selecting a class.");
            }
        }
    }

    /**
     * WHY: Chặn tạo key nếu SystemAdmin chưa cấu hình giá cho center.
     * Logic: partner.resolveCenterId() → tìm CENTER id → check active config.
     * passCategory 1 (Entry) → passType 1. passCategory 2 (Class) → passType 2 hoặc 3.
     */
    private void guardKeyConfigExists(Partner partner, int passCategory) {
        Integer centerId = partner.resolveCenterId();
        if (centerId == null) {
            throw new BusinessException(
                    "Cannot generate key: Partner is not associated with any Center or Complex. "
                    + "Please contact System Admin.");
        }

        int passType = (passCategory == 1) ? 1 : 2;

        boolean hasConfig = keyConfigRepository
                .existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, passType);

        // WHY: Class Pass có thể dùng passType 3 (Session Pass) thay vì 2 (Day Pass)
        if (!hasConfig && passCategory == 2) {
            hasConfig = keyConfigRepository
                    .existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 3);
        }

        if (!hasConfig) {
            String passTypeName = passCategory == 1 ? "Entry Pass" : "Class Pass";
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
        if (keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 2)
            || keyConfigRepository.existsByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, 3)) {
            available.add(2); // Class Pass (Day or Session)
        }
        return available;
    }

    private MoovPassKey buildAndSaveKey(GenerateMoovPassRequest request, Partner partner, ParsedUserId parsed) {
        String keyCode = generateUniqueKeyCode();
        String qrData = qrCodeService.generateQrCode(keyCode);

        var key = MoovPassKey.builder()
                .partnerId(partner.getId())
                .classId(request.passCategory() == 2 ? request.classId() : null)
                .studentId(parsed.studentId())
                .parentId(parsed.parentId())
                .passCategory(request.passCategory())
                .passType(request.passCategory() == 1 ? 1 : 2)
                .totalSessions(request.quantity())
                .remainingSessions(request.quantity())
                .keyCode(keyCode)
                .qrCodeData(qrData)
                .generatedAt(LocalDateTime.now())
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
