package com.moovpark.moovparkbackend.services.executive;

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
@Sql("/revenue/net-revenue-fixture.sql")
class RevenueNetReportingIT {
    @Autowired RevenueLedgerRepository repository;
    final LocalDateTime from=LocalDateTime.of(2026,9,1,0,0),to=LocalDateTime.of(2026,9,30,23,59,59,999999000);
    final LocalDateTime priorFrom=LocalDateTime.of(2026,8,1,0,0),priorTo=LocalDateTime.of(2026,8,31,23,59,59,999999000);
    @Test void matrixTrendContributionsAndSummaryUseTheSameSignedRevenueBasis() {
        var amounts=repository.aggregateGrossByBranch(1,List.of(2,8),priorFrom,from,to,priorTo);
        assertThat(amounts).singleElement().satisfies(row -> {
            assertThat(row.getBranchId()).isEqualTo(2);assertThat(row.getCurValue()).isEqualByComparingTo("1949999");
            assertThat(row.getPrevValue()).isEqualByComparingTo("100000");
        });
        assertThat(repository.revenueTrend(1,List.of(2,8),from,to,"month")).singleElement().satisfies(row -> {
            assertThat(row.getBranchId()).isEqualTo(2);assertThat(row.getBucket()).isEqualTo(from.toLocalDate());
            assertThat(row.getValue()).isEqualByComparingTo("1949999");
        });
        assertThat(repository.breakdownZone(2,from,to).stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("1949999");
        var partners=repository.partnerBreakdownComplex(1,from,to);
        assertThat(partners.stream().filter(row -> Integer.valueOf(2).equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[1]).isEqualByComparingTo("1949999"));
        var gross=repository.breakdownComplex(1,from,to).stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add);
        assertThat(gross).isEqualByComparingTo("2949999");
        assertThat(partners.stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo(gross);
    }
    @Test void reversedActivityRemainsZeroAndNoActivityRemainsAbsent() {
        var rows=repository.aggregateGrossByBranch(1,List.of(4,5),priorFrom,from,to,priorTo);
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.getBranchId()).isEqualTo(4);assertThat(row.getCurValue()).isZero();
        });
        assertThat(repository.reversalTrend(1,List.of(2),from,to,"month")).singleElement()
                .satisfies(row -> assertThat(row.getValue()).isEqualTo(1L));
    }
}
