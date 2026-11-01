package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.services.crm.CrmScope;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Phạm vi dữ liệu của Account và Deal: cùng luật với {@link CrmContactSpecs#visibleTo} (nước mình phụ trách, do mình
 * phụ trách, hoặc chưa gán và nằm trong kho vùng của mình) để ba loại bản ghi không bao giờ lệch nhau về "ai thấy gì".
 *
 * <p>Account còn thấy được khi có ít nhất một người liên hệ mà phạm vi thấy: rep nhận một khách của trung tâm thì phải mở
 * được hồ sơ trung tâm đó, dù owner của account là người khác.</p>
 */
public final class CrmAccountDealSpecs {

    private CrmAccountDealSpecs() {
    }

    /** Ba cột mà luật vùng đọc: nước, người phụ trách, mã tỉnh. */
    private record Columns(Expression<String> country, Expression<Integer> owner, Expression<String> subdivision) {
    }

    public static Specification<CrmAccount> accountVisibleTo(CrmScope scope) {
        if (scope == null) return (root, query, cb) -> cb.disjunction(); // quên truyền phạm vi: đóng còn hơn mở
        if (scope.isGlobal()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Predicate own = rule(scope, cb, new Columns(root.get("country"), root.get("ownerUserId"), root.get("subdivisionCode")));
            // Có người liên hệ nào trong trung tâm mà phạm vi thấy được thì trung tâm cũng thấy được.
            Subquery<Integer> contacts = query.subquery(Integer.class);
            var c = contacts.from(CrmContact.class);
            contacts.select(c.get("id")).where(cb.equal(c.get("accountId"), root.get("id")),
                    CrmContactSpecs.visibleTo(scope).toPredicate(c, query, cb));
            return cb.or(own, cb.exists(contacts));
        };
    }

    public static Specification<CrmDeal> dealVisibleTo(CrmScope scope) {
        if (scope == null) return (root, query, cb) -> cb.disjunction();
        if (scope.isGlobal()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            // Mã tỉnh nằm ở account (deal chỉ giữ nước): JOIN trái để deal vẫn lọt qua luật nước/chủ khi thiếu account.
            From<CrmDeal, CrmAccount> account = root.join("account", jakarta.persistence.criteria.JoinType.LEFT);
            return rule(scope, cb, new Columns(root.get("country"), root.get("ownerUserId"), account.get("subdivisionCode")));
        };
    }

    private static Predicate rule(CrmScope scope, jakarta.persistence.criteria.CriteriaBuilder cb, Columns col) {
        List<Predicate> any = new ArrayList<>();
        if (!scope.countries().isEmpty()) {
            any.add(col.country().in(scope.countries()));
        }
        if (scope.userId() != null) {
            any.add(cb.equal(col.owner(), scope.userId()));
        }
        List<Predicate> covered = new ArrayList<>();
        for (CrmScope.Coverage cov : scope.coverage()) {
            Predicate inCountry = cb.equal(col.country(), cov.country());
            covered.add(cov.subdivisionCode() == null
                    ? inCountry
                    : cb.and(inCountry, cb.equal(col.subdivision(), cov.subdivisionCode())));
        }
        if (!covered.isEmpty()) {
            any.add(cb.and(cb.isNull(col.owner()), cb.or(covered.toArray(new Predicate[0]))));
        }
        return any.isEmpty() ? cb.disjunction() : cb.or(any.toArray(new Predicate[0]));
    }
}
