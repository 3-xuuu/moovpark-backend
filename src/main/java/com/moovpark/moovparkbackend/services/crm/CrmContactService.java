package com.moovpark.moovparkbackend.services.crm;

import static com.moovpark.moovparkbackend.services.crm.CrmInquiryService.NO_NEWSLETTER_TAG;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactCounts;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactDetail;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmStageEvent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmStageEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    /** Cỡ trang lớn nhất của mọi danh sách CRM. */
    public static final int MAX_PAGE_SIZE = 100;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CrmContactRepository contactRepository;
    private final CrmStageEventRepository stageEventRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmAuditService auditService;
    private final UserRepository userRepository;

    /**
     * Cột được phép sắp xếp danh sách. Là danh sách trắng vì giá trị đến từ URL: đưa thẳng vào {@code Sort.by} thì tên
     * thuộc tính lạ gây lỗi 500, và cho sắp theo cả cột mã hoá (email) vốn không có nghĩa. Giai đoạn và nguồn không
     * có trong danh sách: lưu dạng chữ nên sẽ sắp theo ABC, không theo thứ tự phễu bán hàng.
     */
    public enum ContactSort {
        UPDATED("updatedAt", false, false),
        CREATED("createdAt", false, false),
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
        // Người điền form hay tự viết thư tới chỉ hỏi thông tin, chưa đồng ý nhận bản tin. Các nguồn còn lại là dữ liệu
        // nhân viên nhập/nhập file/đồng bộ kèm căn cứ (consentNote), giữ đúng hành vi cũ là đủ điều kiện vào chiến dịch.
        boolean askedOnly = cmd.source() == CrmSource.WEB_CONTACT || cmd.source() == CrmSource.INBOUND;
        applyConsent(created, askedOnly ? CrmConsent.NOT_GIVEN : CrmConsent.GRANTED,
                askedOnly ? null : firstNonBlank(trimOrNull(cmd.consentNote()), "Nguồn " + cmd.source()), null);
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

    private static final Map<String, Integer> PATCH_TEXT_LIMITS = Map.of(
            "centerName", 255, "contactName", 255, "phone", 40, "province", 120, "country", 10);
    private static final BigDecimal EXPECTED_VALUE_MAX = new BigDecimal("999999999999.99");

    /**
     * Sửa thông tin khách theo kiểu JSON merge patch (RFC 7386): trường VẮNG = giữ nguyên, {@code null} = xoá.
     *
     * <p>WHY không dùng một record như trước: record không phân biệt được "vắng" với "null", nên client chỉ muốn đổi số
     * điện thoại lại xoá luôn tên trung tâm. Mọi trường được kiểm tra TRƯỚC khi ghi bất cứ gì, nên một trường sai
     * không để lại bản sửa nửa vời. Trường lạ bị từ chối thay vì lặng lẽ bỏ qua (gõ sai tên trường sẽ không "thành công
     * giả"); email, giai đoạn, người phụ trách, tag và đồng ý có API riêng nên không sửa được ở đây.</p>
     */
    @Transactional
    public ContactDetail patch(Integer id, JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new BusinessException("CRM_PATCH_INVALID", "Nội dung sửa phải là một đối tượng JSON");
        }
        CrmContact c = require(id);
        Map<String, Object> changes = new java.util.LinkedHashMap<>();
        body.fields().forEachRemaining(entry -> changes.put(entry.getKey(), parsePatchValue(entry.getKey(), entry.getValue())));

        changes.forEach((field, value) -> {
            switch (field) {
                case "centerName" -> c.setCenterName((String) value);
                case "contactName" -> c.setContactName((String) value);
                case "phone" -> c.setPhone((String) value);
                case "province" -> c.setProvince((String) value);
                case "country" -> c.setCountry((String) value);
                case "expectedValue" -> c.setExpectedValue((BigDecimal) value);
                case "nextFollowUpAt" -> c.setNextFollowUpAt((LocalDateTime) value);
                default -> throw new IllegalStateException("đã kiểm tra ở parsePatchValue: " + field);
            }
        });
        return toDetail(contactRepository.save(c));
    }

    private Object parsePatchValue(String field, JsonNode node) {
        Integer textLimit = PATCH_TEXT_LIMITS.get(field);
        if (textLimit != null) {
            if (node.isNull()) return null;
            if (!node.isTextual()) throw invalidPatch(field, "phải là chuỗi hoặc null");
            String text = trimOrNull(node.asText());
            if (text != null && text.length() > textLimit) throw invalidPatch(field, "tối đa " + textLimit + " ký tự");
            return text;
        }
        return switch (field) {
            case "expectedValue" -> {
                if (node.isNull()) yield BigDecimal.ZERO; // cột NOT NULL: xoá = 0
                if (!node.isNumber()) throw invalidPatch(field, "phải là số hoặc null");
                BigDecimal value = node.decimalValue();
                if (value.signum() < 0 || value.compareTo(EXPECTED_VALUE_MAX) > 0) throw invalidPatch(field, "ngoài khoảng cho phép");
                yield value.setScale(2, java.math.RoundingMode.HALF_UP);
            }
            case "nextFollowUpAt" -> {
                if (node.isNull()) yield null;
                if (!node.isTextual()) throw invalidPatch(field, "phải là ngày giờ ISO hoặc null");
                try {
                    yield LocalDateTime.parse(node.asText());
                } catch (java.time.format.DateTimeParseException e) {
                    throw invalidPatch(field, "không phải ngày giờ ISO (yyyy-MM-ddTHH:mm)");
                }
            }
            default -> throw new BusinessException("CRM_PATCH_UNKNOWN_FIELD", "Không sửa được trường \"" + field + "\" ở đây");
        };
    }

    private static BusinessException invalidPatch(String field, String why) {
        return new BusinessException("CRM_PATCH_INVALID", "Trường \"" + field + "\" " + why);
    }

    @Transactional
    public ContactDetail setTags(Integer id, Set<String> tags) {
        CrmContact c = require(id);
        Set<String> wanted = normalizeTags(tags);
        // Tag đồng ý do hệ thống giữ theo trạng thái đồng ý: thêm hay gỡ tay sẽ làm hai nơi nói hai điều khác nhau.
        if (wanted.contains(NO_NEWSLETTER_TAG) != c.getTags().contains(NO_NEWSLETTER_TAG)) throw reservedTag();
        c.getTags().clear();
        c.getTags().addAll(wanted);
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
        if (toAdd.contains(NO_NEWSLETTER_TAG) || toRemove.contains(NO_NEWSLETTER_TAG)) throw reservedTag();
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

    private static BusinessException reservedTag() {
        return new BusinessException("CRM_TAG_RESERVED",
                "Tag \"" + NO_NEWSLETTER_TAG + "\" do hệ thống quản lý theo trạng thái đồng ý. Hãy đổi ở mục Đồng ý nhận thư");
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
            if (!CrmAccess.canOwn(owner)) {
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

    /**
     * Ghi nhận đồng ý nhận thư marketing. Chỉ marketing/admin được ghi GRANTED vì đó là lời khẳng định pháp lý rằng
     * khách đã đồng ý; sales vẫn ghi được việc khách rút lại đồng ý (WITHDRAWN) hay chưa đồng ý (NOT_GIVEN) vì đó là
     * hướng an toàn. Khách đã huỷ đăng ký, bounce hoặc báo spam không thể được đặt lại GRANTED: phải để khách tự đăng
     * ký lại, không phải nhân viên gõ tay.
     */
    @Transactional
    public ContactDetail changeConsent(Integer id, ChangeConsent request, Integer actorUserId, boolean actorMayGrant) {
        CrmContact c = require(id);
        CrmConsent to = request.status();
        String basis = trimOrNull(request.basis());
        if (to == CrmConsent.GRANTED) {
            if (!actorMayGrant) {
                throw new ForbiddenException("Chỉ marketing hoặc admin được ghi nhận khách đã đồng ý nhận thư");
            }
            if (basis == null || basis.length() < MIN_CONSENT_BASIS) {
                throw new BusinessException("CRM_CONSENT_BASIS_REQUIRED",
                        "Cần ghi căn cứ khách đồng ý (ở đâu, khi nào, bằng cách nào), ít nhất " + MIN_CONSENT_BASIS + " ký tự");
            }
            if (c.isBlockedFromCampaigns()) {
                throw new BusinessException("CRM_CONSENT_BLOCKED",
                        "Khách đã huỷ đăng ký, bounce hoặc báo spam; chỉ khách tự đăng ký lại mới đồng ý nhận thư được");
            }
        }
        CrmConsent from = c.getMarketingConsent();
        applyConsent(c, to, basis, actorUserId);
        // Căn cứ là văn bản người nhập về việc khách đồng ý như thế nào, không phải email/SĐT của khách.
        auditService.record(CrmAuditService.CONSENT_CHANGE, actorUserId, id, null,
                Map.of("from", from.name(), "to", to.name(), "basis", basis == null ? "" : basis));
        return toDetail(contactRepository.save(c));
    }

    private static final int MIN_CONSENT_BASIS = 10;

    private static void applyConsent(CrmContact c, CrmConsent status, String basis, Integer actorUserId) {
        c.setMarketingConsent(status);
        c.setConsentBasis(basis);
        c.setConsentAt(LocalDateTime.now());
        c.setConsentByUserId(actorUserId);
        if (status == CrmConsent.GRANTED) c.getTags().remove(NO_NEWSLETTER_TAG);
        else c.getTags().add(NO_NEWSLETTER_TAG);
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
    public PageResult<ContactSummary> search(ContactFilter f, Integer viewerId, int page, int size) {
        return search(f, viewerId, page, size, ContactSort.UPDATED, Sort.Direction.DESC);
    }

    @Transactional(readOnly = true)
    public PageResult<ContactSummary> search(ContactFilter f, Integer viewerId, int page, int size, ContactSort sort,
                                             Sort.Direction direction) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        var spec = CrmContactSpecs.fromFilter(f, viewerId).and(sort.orderedBy(direction));
        // Pageable cố ý không có sort: thứ tự do Specification đặt (xem CrmContactSpecs#orderedBy).
        Page<CrmContact> result = contactRepository.findAll(spec, PageRequest.of(safePage, safeSize));
        return new PageResult<>(result.getContent().stream().map(this::toSummary).toList(),
                safePage, safeSize, result.getTotalElements());
    }

    /**
     * Số khách của từng tab trên danh sách (Mới, Chưa gán, Của tôi, Tất cả). Bốn phép đếm cùng đi qua bộ lọc duy nhất nên
     * con số trên tab luôn bằng tổng của danh sách khi bấm vào tab đó.
     *
     * @param newWithinDays "mới" = giai đoạn Mới và tạo trong chừng này ngày
     */
    @Transactional(readOnly = true)
    public ContactCounts counts(Integer viewerId, int newWithinDays) {
        var none = new ContactFilter(null, null, null, null, null, null, null, null, null, null, null);
        var fresh = new ContactFilter(null, CrmStage.NEW, null, null, null, null, null, null, null, null, newWithinDays);
        var unassigned = new ContactFilter(null, null, null, null, null, true, null, null, null, null, null);
        var mine = new ContactFilter(null, null, null, null, true, null, null, null, null, null, null);
        return new ContactCounts(
                contactRepository.count(CrmContactSpecs.fromFilter(fresh, viewerId)),
                contactRepository.count(CrmContactSpecs.fromFilter(unassigned, viewerId)),
                contactRepository.count(CrmContactSpecs.fromFilter(mine, viewerId)),
                contactRepository.count(CrmContactSpecs.fromFilter(none, viewerId)));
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
                c.getNextFollowUpAt(), c.getLastActivityAt(), c.canReceiveCampaign(), Set.copyOf(c.getTags()),
                c.getCreatedAt());
    }

    private ContactDetail toDetail(CrmContact c) {
        return new ContactDetail(c.getId(), c.getCenterName(), c.getContactName(), maskEmail(c.getEmail()),
                maskPhone(c.getPhone()), c.getProvince(), c.getCountry(), c.getSource(), c.getPartnerId(),
                c.getConsentNote(), c.getOwnerUserId(), c.getStage(), c.getLostReason(), c.getExpectedValue(),
                c.getScore(), c.getNextFollowUpAt(), c.getLastActivityAt(), c.getUnsubscribedAt(), c.getBouncedAt(),
                c.getComplainedAt(), c.getCreatedAt(), Set.copyOf(c.getTags()),
                c.getMarketingConsent(), c.getConsentBasis(), c.getConsentAt());
    }

    /** {@code lan@sao-mai.vn} → {@code l***@sao-mai.vn}. */
    static String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }

    /** {@code lan@Sao-Mai.vn} → {@code sao-mai.vn}; null khi không có phần sau @. Dùng để báo cáo nhóm theo domain người nhận. */
    static String domainOf(String email) {
        if (email == null) return null;
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) return null;
        return email.substring(at + 1).trim().toLowerCase(Locale.ROOT);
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

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
