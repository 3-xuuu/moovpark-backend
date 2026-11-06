package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService.DealFilter;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService.DealSort;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Số câu SQL của bảng deal và tóm tắt không phụ thuộc số dòng (không N+1): 5 dòng và 30 dòng chạy cùng số câu. Lớp riêng vì cần
 * bật thống kê Hibernate, nên có Spring context riêng.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "spring.jpa.properties.hibernate.generate_statistics=true"})
@ActiveProfiles("test")
class CrmPipelineQueryCountIT extends CrmScopeTestSupport {

    @Autowired CrmDealService dealService;
    @Autowired CrmPipelineService pipelineService;
    @Autowired CrmAccountRepository accountRepository;
    @Autowired EntityManager em;

    private void addDeals(User rep, int n) {
        for (int i = 0; i < n; i++) {
            Integer contactId = contactService.create(new CreateContact("qc-" + uid() + "@example.com", "TT qc " + uid(), "Lan",
                    null, null, "VN", "test")).id();
            var account = accountRepository.findById(contactRepository.findById(contactId).orElseThrow().getAccountId()).orElseThrow();
            dealService.create(account, new CreateDeal(contactId, rep.getId(), new BigDecimal("10"), null, null), rep.getId(), CrmScope.global(null));
        }
    }

    private long statements(Runnable work) {
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        work.run();
        return stats.getPrepareStatementCount();
    }

    @Test
    @DisplayName("Bảng deal và tóm tắt: cùng số câu SQL với 5 và 30 deal")
    void statementCountDoesNotGrowWithRows() {
        User small = user("Nhỏ", UserRole.SYSTEM_SALES);
        User large = user("Lớn", UserRole.SYSTEM_SALES);
        addDeals(small, 5);
        addDeals(large, 30);
        DealFilter smallFilter = new DealFilter(null, small.getId(), false, false, null, false, false, null);
        DealFilter largeFilter = new DealFilter(null, large.getId(), false, false, null, false, false, null);
        CrmScope scope = CrmScope.global(null);

        long listSmall = statements(() -> assertEquals(5, pipelineService.list(smallFilter, scope, 0, 100, DealSort.UPDATED, Sort.Direction.DESC).items().size()));
        long listLarge = statements(() -> assertEquals(30, pipelineService.list(largeFilter, scope, 0, 100, DealSort.UPDATED, Sort.Direction.DESC).items().size()));
        assertEquals(listSmall, listLarge, "bảng deal: số câu SQL không đổi theo số dòng");

        long sumSmall = statements(() -> pipelineService.summary(smallFilter, scope));
        long sumLarge = statements(() -> pipelineService.summary(largeFilter, scope));
        assertEquals(sumSmall, sumLarge, "tóm tắt: số câu SQL không đổi theo số dòng");
    }
}
