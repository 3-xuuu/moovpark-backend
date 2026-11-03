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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest @ActiveProfiles("test") @Transactional
@Sql("/revenue/custody-refund-fixture.sql")
class CustodyExternalRefundIT {
    @Autowired RevenueLedgerRepository repository;
    final List<RevenueSourceType> excluded=java.util.Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::isReversal).toList();
    final List<RevenueSourceType> cashSources=com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl.CASH_SOURCES;
    final LocalDateTime from=LocalDateTime.of(2026,9,1,0,0),to=LocalDateTime.of(2026,9,30,23,59,59,999999000);
    @Test void knownOutsidePayoutReducesBothCustodyViewsWithoutCountingCreditOrIdCollisions() {
        var root=repository.custodyByBranchComplex(1,excluded,cashSources,from,to);
        assertThat(root).hasSize(3);
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0]) && Integer.valueOf(1).equals(row[1])).toList())
                .singleElement().satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("600"));
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0]) && row[1]==null).toList())
                .singleElement().satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("50"));
        assertThat(root).noneSatisfy(row -> assertThat(row[0]).isEqualTo(8));
        var branch=repository.custodyZone(2,excluded,cashSources,from,to);
        assertThat(branch).hasSize(2);
        assertThat(branch.stream().filter(row -> Integer.valueOf(1).equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[1]).isEqualByComparingTo("600"));
        assertThat(branch.stream().filter(row -> row[0]==null).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[1]).isEqualByComparingTo("50"));
        assertThat(repository.breakdownComplex(1,from,to).stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("540");
    }
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    final LocalDateTime augFrom=LocalDateTime.of(2026,8,1,0,0),augTo=LocalDateTime.of(2026,8,31,23,59,59,999999000);
    private void ledger(String at,String type,int ref,String gross,String cash,Integer custodian) {
        jdbc.update("INSERT INTO revenue_ledger(complex_id,zone_id,custodian_node_id,occurred_at,source_type,source_ref_id,gross_amount,zone_net,complex_net,cash_movement_amount) VALUES (1,2,?,?::timestamp,?,?,?,?,0,?)",
                custodian,at,type,ref,new BigDecimal(gross),new BigDecimal(gross),cash==null?null:new BigDecimal(cash));
    }
    @Test void reusedCreditIsRecognizedRevenueButNeverNewCashInCustody() {
        // 100.01 mixed receipt: 30 credit applied (cash 0) + 70.01 new money; and a 100 top-up paid wholly by credit (cash 0).
        ledger("2026-08-05 10:00:00","REGISTRATION_FEE",200,"30.00","0.00",1);
        ledger("2026-08-05 10:00:00","REGISTRATION_FEE",200,"70.01","70.01",1);
        ledger("2026-08-06 10:00:00","MOOVPASS_TOPUP",201,"100.00","0.00",1);
        // Withdrawal granting credit reverses revenue but pays nothing out; a verified outside refund pays out.
        ledger("2026-08-07 10:00:00","ENROLLMENT_REFUND",5,"-200.00","0.00",1);
        ledger("2026-08-08 10:00:00","ENROLLMENT_REFUND",1,"-40.00","-40.00",1);
        var branch=repository.custodyZone(2,excluded,cashSources,augFrom,augTo);
        assertThat(branch).singleElement().satisfies(row -> {
            assertThat((BigDecimal)row[1]).isEqualByComparingTo("30.01");
            assertThat(((Number)row[2]).longValue()).isZero();
        });
        var root=repository.custodyByBranchComplex(1,excluded,cashSources,augFrom,augTo);
        assertThat(root).singleElement().satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("30.01"));
        // Revenue stays on the signed gross basis: 30 + 70.01 + 100 - 200 - 40.
        assertThat(repository.breakdownComplex(1,augFrom,augTo).stream().map(row -> (BigDecimal)row[1]).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("-39.99");
    }
    @Test void legacyCreditCapableRowWithoutEvidenceIsReportedNotSummedAsGrossOrHidden() {
        ledger("2026-07-05 10:00:00","REGISTRATION_FEE",300,"500.00",null,1);
        ledger("2026-07-06 10:00:00","GUEST_ORDER",301,"50.00",null,1);
        var julFrom=LocalDateTime.of(2026,7,1,0,0);var julTo=LocalDateTime.of(2026,7,31,23,59,59,999999000);
        var branch=repository.custodyZone(2,excluded,cashSources,julFrom,julTo);
        assertThat(branch).singleElement().satisfies(row -> {
            assertThat((BigDecimal)row[1]).isEqualByComparingTo("50.00");   // only the source that cannot reuse credit falls back to gross
            assertThat(((Number)row[2]).longValue()).isEqualTo(1);          // the registration row is flagged
        });
        assertThat(repository.custodyByBranchComplex(1,excluded,cashSources,julFrom,julTo)).singleElement()
                .satisfies(row -> assertThat(((Number)row[3]).longValue()).isEqualTo(1));
        assertThatThrownBy(() -> com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl.requireCashClassified(branch,2))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class)
                .extracting("errorCode").isEqualTo("CUSTODY_CASH_REVIEW_REQUIRED");
    }
    @Test void aRefundOnlyPostingPeriodRemainsNegativeAndScoped() {
        var day=LocalDateTime.of(2026,9,20,0,0);var end=day.plusDays(1).minusNanos(1000);
        assertThat(repository.custodyZone(2,excluded,cashSources,day,end)).singleElement().satisfies(row -> {
            assertThat(row[0]).isEqualTo(1);assertThat((BigDecimal)row[1]).isEqualByComparingTo("-400");
        });
        var root=repository.custodyByBranchComplex(1,excluded,cashSources,day,end);assertThat(root).hasSize(2);
        assertThat(root.stream().filter(row -> Integer.valueOf(2).equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat((BigDecimal)row[2]).isEqualByComparingTo("-400"));
    }
}
