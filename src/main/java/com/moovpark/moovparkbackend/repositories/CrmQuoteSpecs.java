package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.services.crm.CrmScope;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/**
 * Phạm vi dữ liệu của báo giá: báo giá thuộc deal nào thì theo đúng phạm vi của deal đó. Dùng subquery thay vì chép lại
 * luật vùng, để đổi luật ở {@link CrmAccountDealSpecs} là báo giá đổi theo, không lệch.
 */
public final class CrmQuoteSpecs {

    private CrmQuoteSpecs() {
    }

    public static Specification<CrmQuote> visibleTo(CrmScope scope) {
        if (scope == null) return (root, query, cb) -> cb.disjunction(); // quên truyền phạm vi: đóng còn hơn mở
        if (scope.isGlobal()) return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Subquery<Integer> deals = query.subquery(Integer.class);
            var deal = deals.from(CrmDeal.class);
            deals.select(deal.get("id"))
                    .where(CrmAccountDealSpecs.dealVisibleTo(scope).toPredicate(deal, query, cb));
            return root.get("dealId").in(deals);
        };
    }
}
