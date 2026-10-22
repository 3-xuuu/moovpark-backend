package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

class LegacyTuitionCreditMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;
    private String sql(String path) throws Exception {
        try (var in=new ClassPathResource(path).getInputStream()) {return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    @Test void receiptConservesAllLedgersAndRejectsDuplicateOrMismatchedEvidence() throws Exception {
        String schema="legacy_credit_v96_"+java.util.UUID.randomUUID().toString().replace("-","");
        try (var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement=connection.createStatement()) {
                statement.execute(sql("tuition-credit/v96-fixture.sql").replace("legacy_credit_v96_fixture",schema));
                statement.execute(sql("db/migration/V96__legacy_tuition_credit_reconciliation.sql"));
                statement.execute(sql("tuition-credit/v96-assert.sql"));
            } finally {connection.rollback();}
        }
    }
}
