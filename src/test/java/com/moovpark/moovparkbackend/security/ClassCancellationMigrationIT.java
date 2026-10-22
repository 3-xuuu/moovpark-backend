package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

class ClassCancellationMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;
    private String sql(String path) throws Exception {
        try(var in=new ClassPathResource(path).getInputStream()) {return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    @Test void cancellationStopsAdmissionsAndClosesOnlyAfterObligationsAreHandled() throws Exception {
        String schema="cancellation_v99_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("class-cancellation/v99-fixture.sql").replace("cancellation_v99_fixture",schema));
                statement.execute(sql("db/migration/V99__class_cancellation_lifecycle.sql"));
                statement.execute(sql("class-cancellation/v99-assert.sql"));
            } finally {connection.rollback();}
        }
    }
    @Test void guardianChoicesProtectSettlementAndPreserveOldCredits() throws Exception {
        String schema="cancellation_v100_"+java.util.UUID.randomUUID().toString().replace("-","");
        try(var connection=dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()) {
                statement.execute(sql("class-cancellation/v100-fixture.sql").replace("cancellation_v100_fixture",schema));
                statement.execute(sql("db/migration/V99__class_cancellation_lifecycle.sql"));
                statement.execute(sql("db/migration/V100__class_cancellation_guardian_choices.sql"));
                statement.execute(sql("class-cancellation/v100-assert.sql"));
            } finally {connection.rollback();}
        }
    }

}
