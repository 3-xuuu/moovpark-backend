package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

class TuitionCreditMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;
    private String sql(String path) throws Exception {
        try(var in=new ClassPathResource(path).getInputStream()) {return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    @Test void conservesCreditAndRejectsOverdrawAndWrongFunding() throws Exception {
        String schema="credit_v94_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("transfers/v93-fixture.sql").replace("transfer_v93_fixture",schema));
                statement.execute(sql("db/migration/V93__enrollment_transfer_settlements.sql"));
                statement.execute(sql("tuition-credit/v94-fixture.sql"));
                statement.execute(sql("db/migration/V94__tuition_credit_applications.sql"));
                statement.execute(sql("tuition-credit/v94-assert.sql"));
            } finally {connection.rollback();}
        }
    }
    @Test void mixedReceiptsPreserveLegacyCreditAndRejectInvalidOrMutableSettlements() throws Exception {
        String schema="credit_v101_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("transfers/v93-fixture.sql").replace("transfer_v93_fixture",schema));
                statement.execute(sql("db/migration/V93__enrollment_transfer_settlements.sql"));
                statement.execute(sql("tuition-credit/v94-fixture.sql"));
                statement.execute(sql("db/migration/V94__tuition_credit_applications.sql"));
                statement.execute(sql("tuition-credit/v101-fixture.sql"));
                statement.execute(sql("db/migration/V101__mixed_tuition_credit_payments.sql"));
                statement.execute(sql("tuition-credit/v101-assert.sql"));
            } finally {connection.rollback();}
        }
    }
    @Test void approvedTopUpCreditPreservesBudgetLotsReceiptsAndExternalWriterBoundary() throws Exception {
        String schema="credit_v102_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("transfers/v93-fixture.sql").replace("transfer_v93_fixture",schema));
                statement.execute(sql("db/migration/V93__enrollment_transfer_settlements.sql"));
                statement.execute(sql("tuition-credit/v94-fixture.sql"));
                statement.execute(sql("db/migration/V94__tuition_credit_applications.sql"));
                statement.execute(sql("tuition-credit/v101-fixture.sql"));
                statement.execute(sql("db/migration/V101__mixed_tuition_credit_payments.sql"));
                statement.execute(sql("tuition-credit/v101-assert.sql"));
                statement.execute(sql("tuition-credit/v102-fixture.sql"));
                statement.execute(sql("db/migration/V102__tuition_credit_session_topups.sql"));
                statement.execute(sql("tuition-credit/v102-assert.sql"));
            } finally {connection.rollback();}
        }
    }
    @Test void transferCreditPreservesAllExistingSettlementsAndRejectsInvalidOrMutableFunding() throws Exception {
        String schema="credit_v103_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("transfers/v93-fixture.sql").replace("transfer_v93_fixture",schema));
                for (String path:java.util.List.of("db/migration/V93__enrollment_transfer_settlements.sql",
                        "tuition-credit/v94-fixture.sql","db/migration/V94__tuition_credit_applications.sql",
                        "tuition-credit/v101-fixture.sql","db/migration/V101__mixed_tuition_credit_payments.sql","tuition-credit/v101-assert.sql",
                        "tuition-credit/v102-fixture.sql","db/migration/V102__tuition_credit_session_topups.sql","tuition-credit/v102-assert.sql",
                        "tuition-credit/v103-fixture.sql","db/migration/V103__tuition_credit_transfer_payments.sql","tuition-credit/v103-assert.sql"))
                    statement.execute(sql(path));
            } finally {connection.rollback();}
        }
    }

    /** V119 keeps an online credit hold inside its issuance, charge scope and one terminal transition. */
    @Test void onlineCreditHoldStaysWithinItsIssuanceScopeAndTerminalTransition() throws Exception {
        String schema="credit_v119_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("tuition-credit/v119-fixture.sql").replace("tuition_hold_v119_fixture",schema));
                statement.execute(sql("db/migration/V119__tuition_credit_online_holds.sql"));
                statement.execute(sql("tuition-credit/v119-assert.sql"));
            } finally {connection.rollback();}
        }
    }

    /** V121 preserves every installment receipt and never lets allocations exceed the debt. */
    @Test void tuitionInstallmentsAreScopedImmutableAndNeverExceedTheCharge() throws Exception {
        String schema="installment_v121_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("tuition-credit/v121-fixture.sql").replace("tuition_installment_v121_fixture",schema));
                statement.execute(sql("db/migration/V121__tuition_charge_installments.sql"));
                statement.execute(sql("tuition-credit/v121-assert.sql"));
            } finally {connection.rollback();}
        }
    }
}
