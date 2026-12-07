package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.services.crm.CrmScope;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Điều kiện lọc danh sách khách CRM. Chỉ thêm điều kiện cho tham số có giá trị.
 *
 * <p>WHY Specification thay vì một {@code @Query} dài kiểu {@code (:x IS NULL OR c.x = :x)}: Postgres không suy ra
 * được kiểu của tham số NULL ("could not determine data type of parameter") và hàm trên tham số NULL cũng hỏng
 * ("function lower(bytea) does not exist"). Với Specification, tham số NULL không bao giờ được bind vào SQL.</p>
 */
public final class CrmContactSpecs {

    private CrmContactSpecs() {}

    /**
     * Dựng điều kiện từ bộ lọc DUY NHẤT của CRM. Danh sách, bộ lọc đã lưu, chiến dịch và thao tác hàng loạt đều đi qua
     * đây: trước đây mỗi nơi tự ghép một bản và hai bản lệch nhau (tên trường, cách hiểu "im lặng"), nên cùng một bộ
     * lọc có thể chọn hai tập khách khác nhau giữa màn hình và chiến dịch.
     *
     * @param viewerId người đang gọi, để hiểu {@code mine}; null khi không có người dùng (job nền)
     * @param scope    phạm vi dữ liệu của người gọi; ghép vào mọi bộ lọc nên danh sách, đếm, xuất file và chiến dịch tự đúng.
     *                 Job nền truyền {@code CrmScope.global(null)} một cách tường minh, không có đường mặc định "thấy hết".
     * @throws BusinessException CRM_FILTER_INVALID khi {@code minScore}/{@code silentDays} âm, hoặc {@code mine} mà không biết người gọi
     */
    public static Specification<CrmContact> fromFilter(ContactFilter f, Integer viewerId, CrmScope scope) {
        if (f.minScore() != null && f.minScore() < 0) {
            throw new BusinessException("CRM_FILTER_INVALID", "Điểm tối thiểu không được âm");
        }
        if (f.silentDays() != null && f.silentDays() < 0) {
            throw new BusinessException("CRM_FILTER_INVALID", "Số ngày im lặng không được âm");
        }
        if (f.createdWithinDays() != null && f.createdWithinDays() < 0) {
            throw new BusinessException("CRM_FILTER_INVALID", "Số ngày tạo không được âm");
        }
        boolean mine = Boolean.TRUE.equals(f.mine());
        if (mine && viewerId == null) {
            throw new BusinessException("CRM_FILTER_INVALID", "Bộ lọc \"của tôi\" cần biết người dùng");
        }
        LocalDateTime silentBefore = f.silentDays() == null ? null : LocalDateTime.now().minusDays(f.silentDays());
        LocalDateTime createdAfter = f.createdWithinDays() == null ? null : LocalDateTime.now().minusDays(f.createdWithinDays());
        String tag = f.tag() == null ? null : f.tag().trim().toLowerCase(Locale.ROOT);
        return matching(f.stage(), f.source(), mine ? viewerId : f.ownerId(), Boolean.TRUE.equals(f.unassigned()),
                blankToNull(f.province()), f.minScore(), silentBefore, createdAfter, tag, blankToNull(f.q()), blankToNull(f.sla()))
                .and(inCountries(f.countries()))
                .and(inSequence(f.inSequence(), f.sequenceId()))
                .and((root, query, cb) -> cb.isNull(root.get("erasedAt")))
                .and(visibleTo(scope));
    }

    /** Lọc theo nước (người dùng chọn). Khác {@link #visibleTo}: đây là bộ lọc tuỳ chọn, không phải ranh giới quyền. */
    private static Specification<CrmContact> inCountries(java.util.Set<String> countries) {
        if (countries == null || countries.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> root.get("country").in(countries);
    }

    /**
     * Lọc "Trong chuỗi": EXISTS trên bảng enrollment, KHÔNG JOIN, nên khách có nhiều lượt lịch sử không bị nhân bản
     * dòng và tổng trang vẫn đúng. Chỉ ACTIVE/PAUSED là đang mở; FINISHED/STOPPED không tính.
     *
     * <p>{@code inSequence} thắng {@code sequenceId}: chip "Trong chuỗi" không cần biết id chuỗi. {@code false} là
     * "không có chuỗi mở" (dùng được cho chip đối nghĩa), còn {@code sequenceId} chỉ lọc đúng một chuỗi.</p>
     */
    private static Specification<CrmContact> inSequence(Boolean inSequence, Integer sequenceId) {
        if (inSequence == null && sequenceId == null) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Subquery<Integer> sub = query.subquery(Integer.class);
            Root<CrmSequenceEnrollment> enrollment = sub.from(CrmSequenceEnrollment.class);
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(enrollment.get("contactId"), root.get("id")));
            conditions.add(enrollment.get("status").in(CrmSequenceEnrollmentStatus.ACTIVE,
                    CrmSequenceEnrollmentStatus.PAUSED));
            if (inSequence == null) {
                conditions.add(cb.equal(enrollment.get("sequenceId"), sequenceId));
            }
            sub.select(enrollment.get("contactId")).where(conditions.toArray(new Predicate[0]));
            return Boolean.FALSE.equals(inSequence) ? cb.not(cb.exists(sub)) : cb.exists(sub);
        };
    }

    /**
     * Khách mà {@code scope} được thấy: ở nước mình phụ trách, do chính mình phụ trách, hoặc chưa gán và nằm trong kho vùng
     * của mình. GLOBAL không thêm điều kiện nào.
     */
    public static Specification<CrmContact> visibleTo(CrmScope scope) {
        if (scope == null) {
            // Quên truyền phạm vi là lỗi lập trình: đóng (không thấy gì) còn hơn mở.
            return (root, query, cb) -> cb.disjunction();
        }
        if (scope.isGlobal()) {
            return (root, query, cb) -> cb.conjunction();
        }
        return (root, query, cb) -> {
            List<Predicate> any = new ArrayList<>();
            if (!scope.countries().isEmpty()) {
                any.add(root.get("country").in(scope.countries()));
            }
            if (scope.userId() != null) {
                any.add(cb.equal(root.get("ownerUserId"), scope.userId()));
            }
            List<Predicate> covered = new ArrayList<>();
            for (CrmScope.Coverage c : scope.coverage()) {
                Predicate inCountry = cb.equal(root.get("country"), c.country());
                covered.add(c.subdivisionCode() == null
                        ? inCountry
                        : cb.and(inCountry, cb.equal(root.get("subdivisionCode"), c.subdivisionCode())));
            }
            if (!covered.isEmpty()) {
                any.add(cb.and(cb.isNull(root.get("ownerUserId")), cb.or(covered.toArray(new Predicate[0]))));
            }
            // UAT 10.2.1: sales chưa gắn vùng (SYSTEM_SALES HQ) vẫn thấy kho lead chưa gán —
            // lead từ form website không có owner nên trước đây rơi khỏi mọi nhánh visible.
            if (scope.level() == CrmScope.Level.REP && scope.countries().isEmpty() && scope.coverage().isEmpty()) {
                any.add(cb.isNull(root.get("ownerUserId")));
            }
            return any.isEmpty() ? cb.disjunction() : cb.or(any.toArray(new Predicate[0]));
        };
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /**
     * @param silentBefore chỉ lấy khách có mốc hoạt động cuối (hoặc ngày tạo, nếu chưa có) trước thời điểm này
     * @param createdAfter chỉ lấy khách tạo từ thời điểm này trở đi
     * @param province     khớp một phần, không phân biệt hoa thường
     * @param tag          đã chuẩn hoá chữ thường
     * @param q            khớp một phần tên trung tâm / người liên hệ; nếu có "@" thì là địa chỉ email đầy đủ, tra chính xác qua blind index (email mã hoá nên không tìm theo chuỗi con)
     */
    private static Specification<CrmContact> matching(CrmStage stage, CrmSource source, Integer ownerId,
                                                     boolean unassigned, String province, Integer minScore,
                                                     LocalDateTime silentBefore, LocalDateTime createdAfter,
                                                     String tag, String q, String sla) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (stage != null) all.add(cb.equal(root.get("stage"), stage));
            if (source != null) all.add(cb.equal(root.get("source"), source));
            if (ownerId != null) all.add(cb.equal(root.get("ownerUserId"), ownerId));
            if (unassigned) all.add(cb.isNull(root.get("ownerUserId")));
            if (sla != null) {
                com.moovpark.moovparkbackend.models.enums.CrmSlaStatus status;
                try {
                    status = com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.valueOf(sla.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new BusinessException("CRM_FILTER_INVALID", "Trạng thái SLA không hợp lệ: " + sla);
                }
                all.add(cb.equal(root.get("slaStatus"), status));
                if (status == com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.BREACHED) {
                    // Danh sách vi phạm chỉ gồm khách còn mở: deal đã chốt/mất không còn nghĩa vụ phản hồi.
                    all.add(cb.not(root.get("stage").in(CrmStage.WON, CrmStage.LOST)));
                }
            }
            // Chứa + không phân biệt hoa thường, không so bằng: tỉnh do nhân viên gõ tay nên "huế", "Hue City" hay "Huế "
            // phải cùng ra khách ở Huế; so bằng từng ký tự khiến ô lọc gần như không bao giờ ra kết quả.
            if (province != null && !province.isBlank()) {
                all.add(cb.like(cb.lower(root.get("province")),
                        "%" + escapeLike(province.trim().toLowerCase(Locale.ROOT)) + "%", '\\'));
            }
            if (minScore != null) all.add(cb.greaterThanOrEqualTo(root.get("score"), minScore));
            if (silentBefore != null) {
                all.add(cb.lessThan(cb.coalesce(root.<LocalDateTime>get("lastActivityAt"), root.<LocalDateTime>get("createdAt")),
                        silentBefore));
            }
            if (createdAfter != null) all.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), createdAfter));
            // isMember sinh EXISTS trên bảng tag, không JOIN: khách nhiều tag không bị nhân bản dòng làm sai tổng trang.
            if (tag != null && !tag.isBlank()) all.add(cb.isMember(tag, root.<java.util.Set<String>>get("tags")));
            if (q != null && !q.isBlank()) {
                String needle = q.trim().toLowerCase(Locale.ROOT);
                if (needle.contains("@")) {
                    // Email mã hoá nên không tìm theo chuỗi con; gõ nguyên một địa chỉ thì tra chính xác qua blind index.
                    // Là một điều kiện như các điều kiện khác (không phải đường tắt riêng) nên vẫn kết hợp với giai đoạn,
                    // người phụ trách... và danh sách với chiến dịch luôn chọn cùng một tập khách.
                    all.add(cb.equal(root.get("emailHash"), IdentityBlindIndex.hashOf(needle)));
                } else {
                    String pattern = "%" + escapeLike(needle) + "%";
                    all.add(cb.or(
                            cb.like(cb.lower(root.get("centerName")), pattern, '\\'),
                            cb.like(cb.lower(root.get("contactName")), pattern, '\\')));
                }
            }
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    /**
     * Thứ tự sắp xếp danh sách. Làm trong Specification vì {@code Sort.Order.nullsLast()} không dùng được với Criteria
     * ("Applying Null Precedence using Criteria Queries is not yet supported"). Ghép với {@link #matching} bằng
     * {@code and}, và truyền Pageable KHÔNG kèm sort: Spring Data chỉ ghi đè {@code orderBy} khi Pageable có sort.
     *
     * <p>Giá trị trống luôn xuống cuối dù sắp tăng hay giảm: khoá đầu là "có trống không", khoá hai là giá trị, khoá
     * cuối là id để các dòng cùng giá trị có thứ tự cố định giữa các trang. Cột {@code NOT NULL} bỏ khoá đầu: nó vô
     * ích và chặn Postgres đọc thẳng theo index của cột đó (ví dụ {@code idx_crm_contacts_updated}).</p>
     */
    public static Specification<CrmContact> orderedBy(String property, boolean ignoreCase, boolean nullable,
                                                      Sort.Direction direction) {
        return (root, query, cb) -> {
            // Câu đếm tổng (kết quả Long) không cần, và không được có, ORDER BY.
            if (query != null && !Long.class.equals(query.getResultType()) && !long.class.equals(query.getResultType())) {
                Expression<?> value = ignoreCase ? cb.lower(root.<String>get(property)) : root.get(property);
                List<Order> order = new ArrayList<>();
                if (nullable) {
                    order.add(cb.asc(cb.<Integer>selectCase().when(cb.isNull(root.get(property)), 1).otherwise(0)));
                }
                order.add(direction.isAscending() ? cb.asc(value) : cb.desc(value));
                order.add(cb.asc(root.get("id")));
                query.orderBy(order);
            }
            return null;
        };
    }

    /**
     * Khách đến hạn liên hệ lại: có hẹn, hẹn đã tới (hoặc quá hạn) và chưa chốt/mất.
     *
     * @param ownerId chỉ lấy khách của người này; null = mọi khách
     */
    public static Specification<CrmContact> followUpDue(LocalDateTime now, Integer ownerId) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            all.add(cb.isNotNull(root.get("nextFollowUpAt")));
            all.add(cb.lessThanOrEqualTo(root.<LocalDateTime>get("nextFollowUpAt"), now));
            all.add(cb.not(root.get("stage").in(CrmStage.WON, CrmStage.LOST)));
            if (ownerId != null) all.add(cb.equal(root.get("ownerUserId"), ownerId));
            return cb.and(all.toArray(new Predicate[0]));
        };
    }

    /** Khách đã huỷ đăng ký, bị bounce hoặc đã báo spam — tuyệt đối không gửi chiến dịch. */
    public static Specification<CrmContact> blockedFromCampaigns() {
        return (root, query, cb) -> cb.or(
                cb.isNotNull(root.get("unsubscribedAt")),
                cb.isNotNull(root.get("bouncedAt")),
                cb.isNotNull(root.get("complainedAt")),
                // Lead Ads chỉ có SĐT dùng email giả @meta.invalid: không bao giờ là người nhận chiến dịch.
                cb.equal(root.get("emailKind"), CrmEmailKind.PLACEHOLDER));
    }

    /** Khách có căn cứ đồng ý nhận thư marketing. Chiến dịch chỉ gửi cho nhóm này. */
    public static Specification<CrmContact> consentGranted() {
        return consentGranted(java.util.Set.of());
    }

    /**
     * Như {@link #consentGranted()}, và với khách ở nước GDPR còn đòi có căn cứ ghi lại và thời điểm đồng ý: GDPR Điều 7
     * bắt người gửi chứng minh được đồng ý, nên "GRANTED" trơn không đủ.
     */
    public static Specification<CrmContact> consentGranted(java.util.Set<String> gdprCountries) {
        return (root, query, cb) -> {
            Predicate granted = cb.equal(root.get("marketingConsent"), CrmConsent.GRANTED);
            if (gdprCountries.isEmpty()) return granted;
            Predicate documented = cb.and(cb.isNotNull(root.get("consentBasis")), cb.isNotNull(root.get("consentAt")));
            return cb.and(granted, cb.or(cb.not(root.get("country").in(gdprCountries)), documented));
        };
    }

    /** Người dùng gõ % hoặc _ thì tìm đúng ký tự đó, không phải ký tự đại diện. */
    static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Khách đã nhận hoặc đang chờ thư chiến dịch từ mốc {@code since} (trần 1 khách/7 ngày). Dùng chung cho cả
     * chiến dịch nháp và API cũ để hai đường không lệch nhau.
     */
    public static Specification<CrmContact> recentCampaignMail(LocalDateTime since) {
        return (root, query, cb) -> {
            Subquery<Integer> subquery = query.subquery(Integer.class);
            Root<CrmMessage> message = subquery.from(CrmMessage.class);
            subquery.select(message.get("contactId")).where(
                    cb.isNotNull(message.get("campaignId")),
                    cb.or(cb.greaterThanOrEqualTo(message.get("sentAt"), since),
                            cb.and(cb.equal(message.get("status"), CrmMessageStatus.QUEUED),
                                    cb.greaterThanOrEqualTo(message.get("createdAt"), since))));
            return root.get("id").in(subquery);
        };
    }

    /**
     * Khách đã nhận hoặc đang chờ thư TỰ ĐỘNG của chuỗi từ mốc {@code since}. Cùng cửa sổ 7 ngày với chiến dịch: một khách
     * không nhận hai loại thư marketing trong cùng một tuần (Phase 7b, tắt bằng {@code app.crm.sequence.respect-campaign-cap}).
     */
    public static Specification<CrmContact> recentSequenceMail(LocalDateTime since) {
        return (root, query, cb) -> {
            Subquery<Integer> subquery = query.subquery(Integer.class);
            Root<CrmMessage> message = subquery.from(CrmMessage.class);
            subquery.select(message.get("contactId")).where(
                    cb.isNotNull(message.get("sequenceEnrollmentId")),
                    cb.or(cb.greaterThanOrEqualTo(message.get("sentAt"), since),
                            cb.and(cb.equal(message.get("status"), CrmMessageStatus.QUEUED),
                                    cb.greaterThanOrEqualTo(message.get("createdAt"), since))));
            return root.get("id").in(subquery);
        };
    }
}
