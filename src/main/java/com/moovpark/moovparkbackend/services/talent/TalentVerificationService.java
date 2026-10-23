package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentCertificate;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.TalentCertificateRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Admin MoovPark xác minh gia sư: danh tính (chỉ lưu cờ, không lưu ảnh CCCD) và từng chứng chỉ (sau khi xem file).
 * Trung tâm thấy dấu "đã xác minh" trên thẻ ứng viên ở Kanban.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentVerificationService {

    private final TalentProfileRepository profileRepository;
    private final TalentCertificateRepository certificateRepository;

    public record ProfileRow(Integer id, String fullName, String email, String phone, String headline,
                             LocalDateTime identityVerifiedAt, List<CertificateView> certificates, LocalDateTime createdAt) {}

    /**
     * {@code q}: tên chứa chuỗi, hoặc email chính xác (email lưu mã hoá). {@code pendingOnly}: còn chứng chỉ chưa xác minh
     * hoặc chưa xác minh danh tính — hàng chờ việc của admin.
     */
    @Transactional(readOnly = true)
    public Page<ProfileRow> search(String q, boolean pendingOnly, Pageable pageable) {
        Specification<TalentProfile> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String term = q.trim();
                List<Predicate> any = new ArrayList<>(List.of(cb.like(cb.lower(root.get("fullName")), "%" + term.toLowerCase() + "%")));
                IdentityBlindIndex index = IdentityBlindIndex.instance();
                if (term.contains("@") && index != null) any.add(cb.equal(root.get("emailHash"), index.hash(term)));
                where.add(cb.or(any.toArray(new Predicate[0])));
            }
            if (pendingOnly) {
                var unverifiedCert = query.subquery(Integer.class);
                var c = unverifiedCert.from(TalentCertificate.class);
                unverifiedCert.select(c.get("id")).where(cb.equal(c.get("talentProfileId"), root.get("id")), cb.isNull(c.get("verifiedAt")));
                where.add(cb.or(cb.isNull(root.get("identityVerifiedAt")), cb.exists(unverifiedCert)));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
        Pageable paging = PageRequest.of(pageable.getPageNumber(), Math.min(100, Math.max(1, pageable.getPageSize())),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<TalentProfile> page = profileRepository.findAll(spec, paging);
        Map<Integer, List<CertificateView>> certificates = page.isEmpty() ? Map.of()
                : certificateRepository.findByTalentProfileIdInOrderByIdAsc(page.getContent().stream().map(TalentProfile::getId).toList())
                        .stream().collect(Collectors.groupingBy(TalentCertificate::getTalentProfileId,
                                Collectors.mapping(CertificateView::of, Collectors.toList())));
        return page.map(p -> new ProfileRow(p.getId(), p.getFullName(), p.getEmail(), p.getPhone(), p.getHeadline(),
                p.getIdentityVerifiedAt(), certificates.getOrDefault(p.getId(), List.of()), p.getCreatedAt()));
    }

    @Transactional
    public void setIdentityVerified(Integer profileId, boolean verified, Integer adminUserId) {
        TalentProfile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
        profile.setIdentityVerifiedAt(verified ? LocalDateTime.now() : null);
        profile.setIdentityVerifiedByUserId(verified ? adminUserId : null);
        profileRepository.save(profile);
        log.info("Talent identity verified={} profile={} by user={}", verified, profileId, adminUserId);
    }

    @Transactional
    public void setCertificateVerified(Integer certificateId, boolean verified, Integer adminUserId) {
        TalentCertificate certificate = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found."));
        certificate.setVerifiedAt(verified ? LocalDateTime.now() : null);
        certificate.setVerifiedByUserId(verified ? adminUserId : null);
        certificateRepository.save(certificate);
        log.info("Talent certificate verified={} certificate={} by user={}", verified, certificateId, adminUserId);
    }
}
