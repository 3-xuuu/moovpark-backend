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
}
