package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Điều kiện lọc deal cho phễu và bảng deal. Chỉ thêm điều kiện cho tham số có giá trị, như {@link CrmContactSpecs}.
 *
 * <p>"Nguội" ({@link #rotting}) và "chưa có bước tiếp theo" ({@link #noNextStep}) nằm ở đây, trong SQL, thay vì lọc ở Java sau
 * khi đọc: lọc ở Java làm tổng số và số trang sai, và bắt phải đọc cả bảng.</p>
 */
public final class CrmPipelineSpecs {

    private CrmPipelineSpecs() {
    }

    public static Specification<CrmDeal> stages(Set<CrmStage> stages) {
        if (stages == null || stages.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> root.get("stage").in(stages);
    }

    public static Specification<CrmDeal> owner(Integer ownerId, boolean unassigned) {
        if (unassigned) return (root, query, cb) -> cb.isNull(root.get("ownerUserId"));
        if (ownerId == null) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> cb.equal(root.get("ownerUserId"), ownerId);
    }

    public static Specification<CrmDeal> countries(Set<String> countries) {
        if (countries == null || countries.isEmpty()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> root.get("country").in(countries);
    }

    /** Deal còn mở mà khách chính đang quá SLA phản hồi (Phase C). */
    public static Specification<CrmDeal> slaBreached() {
        return (root, query, cb) -> {
            From<CrmDeal, CrmContact> contact = root.join("primaryContact", JoinType.INNER);
            return cb.and(root.get("stage").in(openStages()),
                    cb.equal(contact.get("slaStatus"), com.moovpark.moovparkbackend.models.enums.CrmSlaStatus.BREACHED));
        };
    }

    /** Tên trung tâm chứa chuỗi (không phân biệt hoa thường). */
    public static Specification<CrmDeal> accountNameContains(String q) {
        if (q == null || q.isBlank()) return (root, query, cb) -> cb.conjunction();
        String pattern = "%" + q.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[%_\\\\]", "") + "%";
        return (root, query, cb) -> {
            From<CrmDeal, CrmAccount> account = root.join("account", JoinType.INNER);
            return cb.like(cb.lower(account.get("name")), pattern);
        };
    }

    /**
     * Deal mở đã "nguội": ở giai đoạn quá {@code rottingDays} ngày của giai đoạn đó, tính từ mốc MUỘN hơn giữa lúc vào giai đoạn
     * và hoạt động cuối của khách chính (có hoạt động thì đồng hồ chạy lại).
     */
    public static Specification<CrmDeal> rotting(LocalDateTime now) {
        return (root, query, cb) -> {
            From<CrmDeal, CrmContact> contact = root.join("primaryContact", JoinType.LEFT);
            Expression<LocalDateTime> since = sinceOf(root, contact, cb);
            List<Predicate> any = new ArrayList<>();
            for (CrmStage stage : CrmStage.values()) {
                if (stage.rottingDays() == null) continue; // WON/LOST không có "nguội"
                any.add(cb.and(cb.equal(root.get("stage"), stage), cb.lessThan(since, now.minusDays(stage.rottingDays()))));
            }
            return cb.or(any.toArray(new Predicate[0]));
        };
    }

    /** Deal mở mà khách chính không có việc mở nào và không có hẹn liên hệ lại (hoặc deal không có khách chính). */
    public static Specification<CrmDeal> noNextStep() {
        return (root, query, cb) -> {
            From<CrmDeal, CrmContact> contact = root.join("primaryContact", JoinType.LEFT);
            Subquery<Integer> openTask = query.subquery(Integer.class);
            Root<CrmTask> t = openTask.from(CrmTask.class);
            openTask.select(t.get("id")).where(cb.equal(t.get("contactId"), root.get("primaryContactId")), cb.isNull(t.get("doneAt")));
            return cb.and(root.get("stage").in(openStages()), cb.isNull(contact.get("nextFollowUpAt")), cb.not(cb.exists(openTask)));
        };
    }

    private static Expression<LocalDateTime> sinceOf(Root<CrmDeal> root, From<CrmDeal, CrmContact> contact, CriteriaBuilder cb) {
        // GREATEST của Postgres bỏ qua NULL: khách chưa có hoạt động nào thì mốc là lúc vào giai đoạn.
        return cb.function("greatest", LocalDateTime.class, root.get("stageEnteredAt"), contact.get("lastActivityAt"));
    }

    public static List<CrmStage> openStages() {
        return java.util.Arrays.stream(CrmStage.values()).filter(s -> !s.isClosed()).toList();
    }
}
