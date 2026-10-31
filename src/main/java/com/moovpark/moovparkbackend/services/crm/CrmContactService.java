package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.UpdateContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactDetail;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmStageEvent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmStageEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Khách hàng của CRM: tạo/đồng bộ không trùng, lọc, tag, giai đoạn bán, người phụ trách.
 *
 * <p>Quyền KHÔNG kiểm ở đây mà ở {@code @PreAuthorize} của controller: service này được cả job đồng bộ
 * (không có người dùng) lẫn controller gọi.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmContactService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CrmContactRepository contactRepository;
    private final CrmStageEventRepository stageEventRepository;
    private final CrmMessageRepository messageRepository;
    private final UserRepository userRepository;

    /** Điều kiện lọc danh sách. Tham số nào null/false thì bỏ qua. */
    public record Filter(CrmStage stage, CrmSource source, Integer ownerId, boolean unassigned, String province,
                         Integer minScore, Integer silentDays, String tag, String q) {}

    /**
     * Cột được phép sắp xếp danh sách. Là danh sách trắng vì giá trị đến từ URL: đưa thẳng vào {@code Sort.by} thì tên
     * thuộc tính lạ gây lỗi 500, và cho sắp theo cả cột mã hoá (email) vốn không có nghĩa. Giai đoạn và nguồn không
     * có trong danh sách: lưu dạng chữ nên sẽ sắp theo ABC, không theo thứ tự phễu bán hàng.
     */
    public enum ContactSort {
        UPDATED("updatedAt", false, false),
        CENTER("centerName", true, true),
        PROVINCE("province", true, true),
        SCORE("score", false, false),
        LAST_ACTIVITY("lastActivityAt", false, true);

        private final String property;
        private final boolean ignoreCase;
        /** Cột có cho phép NULL không. Khớp {@code crm_contacts}: updated_at và score là NOT NULL. */
        private final boolean nullable;

        ContactSort(String property, boolean ignoreCase, boolean nullable) {
            this.property = property;
            this.ignoreCase = ignoreCase;
            this.nullable = nullable;
        }

        /**
         * Giá trị trống (chưa có tỉnh, chưa từng liên hệ) luôn xuống cuối dù sắp tăng hay giảm, và id là khoá phụ để
         * các khách cùng giá trị có thứ tự cố định giữa các trang. Xem {@link CrmContactSpecs#orderedBy}.
         */
        Specification<CrmContact> orderedBy(Sort.Direction direction) {
            return CrmContactSpecs.orderedBy(property, ignoreCase, nullable, direction);
        }
    }

    /** Dữ liệu đưa vào khi tạo hoặc đồng bộ một khách. */
    public record UpsertCommand(String email, String centerName, String contactName, String phone, String province,
                                String country, CrmSource source, Integer sourceRefId, Integer partnerId,
                                String consentNote) {}

    public record UpsertOutcome(CrmContact contact, boolean created) {}

    // ───────────────────────── ghi ─────────────────────────

    /**
     * Thêm khách mới, hoặc bổ sung chỗ còn trống của khách đã có (trùng theo email).
     *
     * <p>WHY chỉ điền chỗ trống, không ghi đè: nhân viên có thể đã sửa tên/số điện thoại bằng tay, đồng bộ
     * đêm không được xoá công của họ. Giai đoạn bán, người phụ trách, tag cũng không bị đụng.</p>
     */
    @Transactional
    public UpsertOutcome upsert(UpsertCommand cmd) {
        String email = normalizeEmail(cmd.email());
        var existing = contactRepository.findByEmail(email);
        if (existing.isPresent()) {
            CrmContact c = existing.get();
            if (isBlank(c.getCenterName())) c.setCenterName(trimOrNull(cmd.centerName()));
            if (isBlank(c.getContactName())) c.setContactName(trimOrNull(cmd.contactName()));
            if (isBlank(c.getPhone())) c.setPhone(trimOrNull(cmd.phone()));
            if (isBlank(c.getProvince())) c.setProvince(trimOrNull(cmd.province()));
            if (isBlank(c.getCountry())) c.setCountry(trimOrNull(cmd.country()));
            if (c.getPartnerId() == null) c.setPartnerId(cmd.partnerId());
            return new UpsertOutcome(contactRepository.save(c), false);
        }
        CrmContact created = CrmContact.builder()
                .email(email)
                // emailHash được @PrePersist ghi đè; đặt trước để thoả NOT NULL khi Spring chưa khởi động xong (unit test).
                .emailHash(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email))
                .centerName(trimOrNull(cmd.centerName()))
                .contactName(trimOrNull(cmd.contactName()))
                .phone(trimOrNull(cmd.phone()))
                .province(trimOrNull(cmd.province()))
                .country(trimOrNull(cmd.country()))
                .source(cmd.source())
                .sourceRefId(cmd.sourceRefId())
                .partnerId(cmd.partnerId())
                .consentNote(trimOrNull(cmd.consentNote()))
                .build();
        return new UpsertOutcome(contactRepository.save(created), true);
    }

    @Transactional
    public ContactDetail create(CreateContact request) {
        UpsertOutcome outcome = upsert(new UpsertCommand(request.email(), request.centerName(), request.contactName(),
                request.phone(), request.province(), request.country(), CrmSource.MANUAL, null, null,
                request.consentNote()));
        if (!outcome.created()) {
            throw new BusinessException("CRM_CONTACT_EXISTS", "Email này đã có trong CRM");
        }
        return toDetail(outcome.contact());
    }

    @Transactional
    public ContactDetail update(Integer id, UpdateContact request) {
        CrmContact c = require(id);
        c.setCenterName(trimOrNull(request.centerName()));
        c.setContactName(trimOrNull(request.contactName()));
        c.setPhone(trimOrNull(request.phone()));
        c.setProvince(trimOrNull(request.province()));
        c.setCountry(trimOrNull(request.country()));
        return toDetail(contactRepository.save(c));
    }

    @Transactional
    public ContactDetail setTags(Integer id, Set<String> tags) {
        CrmContact c = require(id);
        c.getTags().clear();
        tags.stream().map(CrmContactService::normalizeTag).filter(t -> !t.isEmpty()).forEach(c.getTags()::add);
        return toDetail(contactRepository.save(c));
    }

    /**
     * Thêm và/hoặc gỡ tag cho các khách đã chọn trong MỘT transaction: lỗi giữa chừng thì không khách nào bị đổi
     * nửa vời. Id không tồn tại bị bỏ qua. Vừa thêm vừa gỡ cùng một tag thì gỡ thắng (gỡ chạy sau).
     *
     * @return số khách tìm thấy và đã áp tag
     */
    @Transactional
    public int bulkTags(List<Integer> contactIds, Set<String> add, Set<String> remove) {
        Set<String> toAdd = normalizeTags(add);
        Set<String> toRemove = normalizeTags(remove);
        if (toAdd.isEmpty() && toRemove.isEmpty()) {
            throw new BusinessException("CRM_TAGS_REQUIRED", "Chọn ít nhất một tag để thêm hoặc gỡ");
        }
        List<CrmContact> contacts = contactRepository.findAllById(contactIds);
        for (CrmContact c : contacts) {
            c.getTags().addAll(toAdd);
            c.getTags().removeAll(toRemove);
        }
        contactRepository.saveAll(contacts);
        return contacts.size();
    }

    private static Set<String> normalizeTags(Set<String> raw) {
        if (raw == null) return Set.of();
        return raw.stream().map(CrmContactService::normalizeTag).filter(t -> !t.isEmpty()).collect(Collectors.toSet());
    }

    @Transactional
    public ContactDetail changeStage(Integer id, ChangeStage request, Integer actorUserId) {
        CrmContact c = require(id);
        CrmStage to = request.stage();
        String reason = trimOrNull(request.lostReason());
        if (to == CrmStage.LOST && reason == null) {
            throw new BusinessException("CRM_LOST_REASON_REQUIRED", "Chuyển sang Mất phải ghi lý do");
        }
        // Lý do mất chỉ có nghĩa khi đang ở LOST; mở lại khách thì xoá để không hiện lý do cũ.
        String lostReason = to == CrmStage.LOST ? reason : null;

        CrmStage expected = request.expectedStage();
        if (expected != null) {
            // WHY một UPDATE có điều kiện chứ không so sánh trong bộ nhớ rồi ghi: hai người kéo cùng một thẻ cùng lúc
            // đều đọc thấy giai đoạn cũ; chỉ UPDATE có điều kiện mới cho đúng một người thắng.
            if (contactRepository.changeStageIfCurrent(id, expected, to, lostReason, LocalDateTime.now()) == 0) {
                throw new ConflictException("CRM_CONFLICT", "Khách vừa được người khác chuyển giai đoạn. Hãy tải lại rồi thử lại");
            }
            if (to != expected) {
                stageEventRepository.save(CrmStageEvent.builder()
                        .contactId(id).fromStage(expected).toStage(to).actorUserId(actorUserId).build());
            }
            return toDetail(require(id)); // UPDATE đã xoá persistence context: đọc lại bản mới
        }

        if (to != c.getStage()) {
            recordStage(c, to, actorUserId);
        }
        c.setLostReason(lostReason);
        return toDetail(contactRepository.save(c));
    }

    /**
     * Lần liên hệ đầu tiên tự đưa khách NEW sang CONTACTED, như phễu tuyển sinh. Gọi từ ghi chú cuộc gọi và từ gửi thư.
     * Không làm gì nếu khách đã đi xa hơn NEW.
     */
    @Transactional
    public void markContactedIfNew(CrmContact c, Integer actorUserId) {
        if (c.getStage() == CrmStage.NEW) {
            recordStage(c, CrmStage.CONTACTED, actorUserId);
        }
    }

    @Transactional
    public ContactDetail assignOwner(Integer id, AssignOwner request) {
        CrmContact c = require(id);
        Integer ownerUserId = request.ownerUserId();
        if (ownerUserId != null) {
            User owner = userRepository.findById(ownerUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng " + ownerUserId));
            boolean canOwn = owner.isEnabled()
                    && (owner.getRoles().contains(UserRole.SYSTEM_SALES) || owner.getRoles().contains(UserRole.SYSTEM_ADMIN));
            if (!canOwn) {
                throw new BusinessException("CRM_OWNER_INVALID", "Người phụ trách phải là sales hệ thống đang hoạt động");
            }
        }

        boolean expectUnassigned = Boolean.TRUE.equals(request.expectUnassigned());
        if (request.expectedOwnerUserId() != null || expectUnassigned) {
            // Cùng lý do với changeStage: so sánh và ghi phải là một câu UPDATE.
            LocalDateTime now = LocalDateTime.now();
            int changed = expectUnassigned
                    ? contactRepository.assignOwnerIfUnassigned(id, ownerUserId, now)
                    : contactRepository.assignOwnerIfCurrent(id, request.expectedOwnerUserId(), ownerUserId, now);
            if (changed == 0) {
                throw new ConflictException("CRM_CONFLICT", "Người phụ trách vừa được đổi. Hãy tải lại rồi thử lại");
            }
            return toDetail(require(id));
        }
        c.setOwnerUserId(ownerUserId);
        return toDetail(contactRepository.save(c));
    }

    /** Huỷ đăng ký không rõ chiến dịch nào (link đời cũ, hoặc nhân viên huỷ hộ): ghi vào thư chiến dịch gần nhất. */
    @Transactional
    public void unsubscribe(Integer id) {
        unsubscribe(id, null);
    }

    /**
     * Khách tự huỷ đăng ký nhận chiến dịch. Idempotent: bấm lại không đổi mốc đã ghi.
     *
     * @param campaignId chiến dịch chứa link khách vừa bấm (từ token v2), null nếu không biết
     */
    @Transactional
    public void unsubscribe(Integer id, Integer campaignId) {
        require(id); // 404 nếu không có
        LocalDateTime now = LocalDateTime.now();
        contactRepository.markUnsubscribed(id, now);
        // Ghi cả vào thư chiến dịch để số liệu huỷ đúng chiến dịch, không tính cho mọi chiến dịch khách từng nhận.
        if (campaignId != null) {
            messageRepository.markUnsubscribedInCampaign(id, campaignId, now);
        } else {
            messageRepository.markUnsubscribedInLatestCampaign(id, now);
        }
    }

    private void recordStage(CrmContact c, CrmStage to, Integer actorUserId) {
        stageEventRepository.save(CrmStageEvent.builder()
                .contactId(c.getId()).fromStage(c.getStage()).toStage(to).actorUserId(actorUserId).build());
        c.setStage(to);
    }

    // ───────────────────────── đọc ─────────────────────────

    /** Thứ tự mặc định: khách mới cập nhật nhất trước. */
    @Transactional(readOnly = true)
    public PageResult<ContactSummary> search(Filter f, int page, int size) {
        return search(f, page, size, ContactSort.UPDATED, Sort.Direction.DESC);
    }

    @Transactional(readOnly = true)
    public PageResult<ContactSummary> search(Filter f, int page, int size, ContactSort sort, Sort.Direction direction) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        // Email mã hoá nên không tìm theo chuỗi con; gõ nguyên một địa chỉ email thì tra chính xác qua blind index.
        String q = trimOrNull(f.q());
        if (q != null && q.contains("@")) {
            var hit = contactRepository.findByEmail(q);
            List<ContactSummary> items = hit.map(c -> List.of(toSummary(c))).orElse(List.of());
            return new PageResult<>(items, 0, safeSize, items.size());
        }

        LocalDateTime silentBefore = f.silentDays() == null ? null : LocalDateTime.now().minusDays(f.silentDays());
        var spec = CrmContactSpecs.matching(f.stage(), f.source(), f.ownerId(), f.unassigned(),
                trimOrNull(f.province()), f.minScore(), silentBefore, f.tag() == null ? null : normalizeTag(f.tag()), q)
                .and(sort.orderedBy(direction));
        // Pageable cố ý không có sort: thứ tự do Specification đặt (xem CrmContactSpecs#orderedBy).
        Page<CrmContact> result = contactRepository.findAll(spec, PageRequest.of(safePage, safeSize));
        return new PageResult<>(result.getContent().stream().map(this::toSummary).toList(),
                safePage, safeSize, result.getTotalElements());
    }

    /** Khách đến hạn liên hệ lại, hẹn cũ nhất trước (quá hạn lâu nhất lên đầu). */
    @Transactional(readOnly = true)
    public PageResult<ContactSummary> followUps(Integer ownerId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Page<CrmContact> result = contactRepository.findAll(CrmContactSpecs.followUpDue(LocalDateTime.now(), ownerId),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "nextFollowUpAt")
                        .and(Sort.by(Sort.Direction.ASC, "id"))));
        return new PageResult<>(result.getContent().stream().map(this::toSummary).toList(),
                safePage, safeSize, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ContactDetail detail(Integer id) {
        return toDetail(require(id));
    }

    /** Nạp khách hoặc ném 404. Dùng chung cho các service CRM khác. */
    public CrmContact require(Integer id) {
        return contactRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách CRM " + id));
    }

    // ───────────────────────── ánh xạ ─────────────────────────

    private ContactSummary toSummary(CrmContact c) {
        return new ContactSummary(c.getId(), c.getCenterName(), c.getContactName(), maskEmail(c.getEmail()),
                c.getProvince(), c.getSource(), c.getStage(), c.getOwnerUserId(), c.getScore(),
                c.getNextFollowUpAt(), c.getLastActivityAt(), c.canReceiveCampaign(), Set.copyOf(c.getTags()));
    }

    private ContactDetail toDetail(CrmContact c) {
        return new ContactDetail(c.getId(), c.getCenterName(), c.getContactName(), maskEmail(c.getEmail()),
                maskPhone(c.getPhone()), c.getProvince(), c.getCountry(), c.getSource(), c.getPartnerId(),
                c.getConsentNote(), c.getOwnerUserId(), c.getStage(), c.getLostReason(), c.getExpectedValue(),
                c.getScore(), c.getNextFollowUpAt(), c.getLastActivityAt(), c.getUnsubscribedAt(), c.getBouncedAt(),
                c.getComplainedAt(), c.getCreatedAt(), Set.copyOf(c.getTags()));
    }

    /** {@code lan@sao-mai.vn} → {@code l***@sao-mai.vn}. */
    static String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }

    /** Chỉ giữ 3 số cuối. */
    static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        String digits = phone.replaceAll("\\D", "");
        return digits.length() <= 3 ? "***" : "***" + digits.substring(digits.length() - 3);
    }

    // ───────────────────────── tiện ích ─────────────────────────

    static String normalizeEmail(String raw) {
        String email = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw new BusinessException("CRM_EMAIL_INVALID", "Email không hợp lệ");
        }
        return email;
    }

    static String normalizeTag(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
