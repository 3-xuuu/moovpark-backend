package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

class LegacyPointAllocationMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;
    private String sql(String path) throws Exception {
        try(var in=new ClassPathResource(path).getInputStream()) {return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    @Test void evidenceIsImmutableScopedAndAllocatesExactDebit() throws Exception {
        String schema="allocation_v98_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("tuition-credit/v98-fixture.sql").replace("allocation_v98_fixture",schema));
                statement.execute(sql("db/migration/V98__legacy_point_allocation_reviews.sql"));
                statement.execute(sql("tuition-credit/v98-assert.sql"));
            } finally {connection.rollback();}
        }
    }
    @Test void manualPaidPointReductionAcceptsEvidenceAfterV110() throws Exception {
        String schema="allocation_v110_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("tuition-credit/v98-fixture.sql").replace("allocation_v98_fixture",schema));
                statement.execute(sql("db/migration/V98__legacy_point_allocation_reviews.sql"));
                statement.execute(sql("db/migration/V110__legacy_point_review_manual_adjustment.sql"));
                statement.execute(sql("tuition-credit/v110-assert.sql"));
            } finally {connection.rollback();}
        }
    }
}
