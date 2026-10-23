package com.moovpark.moovparkbackend.services.executive;

import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @ActiveProfiles("test") @Transactional
@Sql("/revenue/custody-refund-fixture.sql")
class CustodyExternalRefundIT {
    @Autowired RevenueLedgerRepository repository;
    final List<RevenueSourceType> excluded=java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList();
    final LocalDateTime from=LocalDateTime.of(2026,9,1,0,0),to=LocalDateTime.of(2026,9,30,23,59,59,999999000);
    @Test void knownOutsidePayoutReducesBothCustodyViewsWithoutCountingCreditOrIdCollisions() {
        var root=repository.custodyByBranchComplex(1,excluded,from,to);
        assertThat(root).hasSize(3);
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0]) && Integer.valueOf(1).equals(row[1])).toList())
                .singleElement().satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("600"));
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0]) && row[1]==null).toList())
                .singleElement().satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("50"));
        assertThat(root).noneSatisfy(row -> assertThat(row[0]).isEqualTo(8));
        var branch=repository.custodyZone(2,excluded,from,to);
        assertThat(branch).hasSize(2);
        assertThat(branch.stream().filter(row -> Integer.valueOf(1).equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[1]).isEqualByComparingTo("600"));
        assertThat(branch.stream().filter(row -> row[0]==null).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[1]).isEqualByComparingTo("50"));
        assertThat(repository.breakdownComplex(1,from,to).stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("540");
    }
    @Test void aRefundOnlyPostingPeriodRemainsNegativeAndScoped() {
        var day=LocalDateTime.of(2026,9,20,0,0);var end=day.plusDays(1).minusNanos(1000);
        assertThat(repository.custodyZone(2,excluded,day,end)).singleElement().satisfies(row -> {
            assertThat(row[0]).isEqualTo(1);assertThat((BigDecimal)row[1]).isEqualByComparingTo("-400");
        });
        var root=repository.custodyByBranchComplex(1,excluded,day,end);assertThat(root).hasSize(2);
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("-400"));
    }
}
