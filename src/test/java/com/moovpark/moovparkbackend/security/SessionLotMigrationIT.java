package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Backfill prices only when the old receipt/request identifies a lot unambiguously. */
class SessionLotMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;

    private String sql(String path) throws IOException {
        try (var input = new ClassPathResource(path).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test void historicalEvidenceAndAmbiguousLots() throws Exception {
        String schema = "c2_v92_" + java.util.UUID.randomUUID().toString().replace("-", "");
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.execute(sql("session-lots/v92-fixture.sql").replace("c2_backfill_fixture", schema));
                statement.execute(sql("db/migration/V92__session_purchase_lots.sql"));
                statement.execute(sql("session-lots/v92-assert.sql"));
            } finally {
                // Test schema, fixtures and migration changes are isolated from the application's schema.
                connection.rollback();
            }
        }
    }
}
