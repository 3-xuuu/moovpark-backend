package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

class TransactionCurrencyMigrationIT extends RoleAuditTestSupport {
    @Autowired DataSource dataSource;

    @Test void preservesUnknownHistoryAndRejectsCurrencyChangesAndWrongAdjustments() throws Exception {
        String schema = "currency_" + java.util.UUID.randomUUID().toString().replace("-", "");
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                for (String path : java.util.List.of("revenue/v104-fixture.sql",
                        "db/migration/V104__transaction_currency_snapshots.sql", "revenue/v104-assert.sql")) {
                    try (var input = new ClassPathResource(path).getInputStream()) {
                        statement.execute(new String(input.readAllBytes(), StandardCharsets.UTF_8)
                                .replace("currency_fixture", schema));
                    }
                }
            } finally {
                connection.rollback();
            }
        }
    }
}
