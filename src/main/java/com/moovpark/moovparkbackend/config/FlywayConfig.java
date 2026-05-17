package com.moovpark.moovparkbackend.config;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FlywayConfig — auto repair truoc migrate.
 *
 * VAN DE GIAI QUYET:
 *   Khi 1 migration FAIL giua chung (vd Postgres reject "ADD NOT NULL" vao
 *   table khong empty khi khong co default), Flyway insert row vao `flyway_schema_history` voi
 *   `success = 0`. Lan run sau, Flyway throw "Detected failed migration to
 *   version X" va tu choi tiep tuc cho den khi developer chay `flyway repair`
 *   thu cong.
 *
 * GIAI PHAP:
 *   FlywayMigrationStrategy override default behavior:
 *     1) Goi repair() truoc -> xoa row failed/lo lung khoi schema_history.
 *     2) Goi migrate() -> chay lai migration (idempotent bang IF [NOT] EXISTS).
 *
 * AN TOAN VI SAO?
 *   - Tat ca migration cua chung ta DEU idempotent (wrap bang IF [NOT] EXISTS).
 *     Re-run khong throw, khong tao duplicate object, khong drop nham.
 *   - repair() chi xoa metadata row, KHONG dung vao DB schema thuc te.
 *
 * KHI NAO TAT?
 *   - Production stable: tat (xoa class nay) de bat developer phai investigate
 *     manually khi migration fail (tranh masking bug nghiem trong).
 */
@Configuration
public class FlywayConfig {

    @Bean
    public FlywayMigrationStrategy repairBeforeMigrate() {
        return flyway -> {
            flyway.repair();
            flyway.migrate();
        };
    }
}
