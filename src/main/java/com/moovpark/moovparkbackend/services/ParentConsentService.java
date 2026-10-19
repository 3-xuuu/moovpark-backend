package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.ParentConsent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.repositories.ParentConsentRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sổ đồng ý theo mục đích (audit A13-01/Q37). Mỗi lần đồng ý / rút đồng ý ghi một dòng mới; trạng thái hiện tại là
 * dòng mới nhất của từng mục đích. Mục đích chưa có dòng nào = CHƯA đồng ý (im lặng không phải đồng ý).
 */
@Service
@RequiredArgsConstructor
public class ParentConsentService {

    public static final Set<String> SOURCES = Set.of("WEBSITE", "APP", "STAFF", "PAPER");

    private final ParentConsentRepository repository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;

    public record ConsentState(ConsentPurpose purpose, boolean granted, String source, String noticeVersion,
                               LocalDateTime recordedAt) {}

    /**
     * Ghi một lần đồng ý / rút đồng ý. Không ghi dòng mới nếu trạng thái hiện tại đã đúng giá trị (idempotent), trừ lần
     * đầu tiên của mục đích đó.
     *
     * @return true nếu đã ghi dòng mới
     */
    @Transactional
    public boolean record(Integer parentId, ConsentPurpose purpose, boolean granted, String source,
                          String noticeVersion, Integer actorUserId) {
        if (!SOURCES.contains(source)) {
            throw new BusinessException("CONSENT_SOURCE_INVALID", "Consent source must be WEBSITE, APP, STAFF or PAPER.");
        }
        var current = repository.findFirstByParentIdAndPurposeOrderByIdDesc(parentId, purpose);
        if (current.isPresent() && current.get().isGranted() == granted) return false;
        repository.save(ParentConsent.builder().parentId(parentId).purpose(purpose).granted(granted)
                .source(source).noticeVersion(noticeVersion).actorUserId(actorUserId).build());
        if (purpose == ConsentPurpose.MARKETING) syncMarketingFlag(parentId, granted, source);
        return true;
    }

    /** Win-back (V74) đọc cờ trên {@code parents}; giữ cờ đó khớp sổ. Cột nguồn của V74 chỉ nhận APP | STAFF. */
    private void syncMarketingFlag(Integer parentId, boolean granted, String source) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId));
        if (parent.isMarketingConsent() == granted) return;
        parent.setMarketingConsent(granted);
        parent.setMarketingConsentAt(LocalDateTime.now());
        parent.setMarketingConsentSource("PAPER".equals(source) || "STAFF".equals(source) ? "STAFF" : "APP");
        parentRepository.save(parent);
    }

    /** Trạng thái hiện tại của cả bốn mục đích; mục đích chưa từng ghi → granted=false, recordedAt=null. */
    @Transactional(readOnly = true)
    public List<ConsentState> status(Integer parentId) {
        Map<ConsentPurpose, ParentConsent> latest = new EnumMap<>(ConsentPurpose.class);
        // Danh sách sắp id giảm dần: dòng đầu tiên gặp của mỗi mục đích là dòng mới nhất.
        for (ParentConsent row : repository.findByParentIdOrderByIdDesc(parentId)) latest.putIfAbsent(row.getPurpose(), row);
        return java.util.Arrays.stream(ConsentPurpose.values()).map(p -> {
            ParentConsent row = latest.get(p);
            return row == null ? new ConsentState(p, false, null, null, null)
                    : new ConsentState(p, row.isGranted(), row.getSource(), row.getNoticeVersion(), row.getCreatedAt());
        }).toList();
    }

    @Transactional(readOnly = true)
    public boolean hasGranted(Integer parentId, ConsentPurpose purpose) {
        return repository.findFirstByParentIdAndPurposeOrderByIdDesc(parentId, purpose)
                .map(ParentConsent::isGranted).orElse(false);
    }

    /** Nhân viên nhập hộ (phiếu giấy hoặc phụ huynh nói trực tiếp); phụ huynh của trung tâm khác → 404. */
    @Transactional
    public List<ConsentState> recordByStaff(Integer parentId, Map<ConsentPurpose, Boolean> choices, String source,
                                            String noticeVersion, Integer rootId, Integer actorUserId) {
        assertParentInTenant(parentId, rootId);
        if (!"STAFF".equals(source) && !"PAPER".equals(source)) {
            throw new BusinessException("CONSENT_SOURCE_INVALID", "Staff can only record consent as STAFF or PAPER.");
        }
        choices.forEach((purpose, granted) -> record(parentId, purpose, Boolean.TRUE.equals(granted), source, noticeVersion, actorUserId));
        return status(parentId);
    }

    @Transactional(readOnly = true)
    public List<ConsentState> statusByStaff(Integer parentId, Integer rootId) {
        assertParentInTenant(parentId, rootId);
        return status(parentId);
    }

    private void assertParentInTenant(Integer parentId, Integer rootId) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent not found: " + parentId));
        Integer parentRoot = partnerRepository.findById(parent.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootId.equals(parentRoot)) throw new ResourceNotFoundException("Parent not found: " + parentId);
    }
}
