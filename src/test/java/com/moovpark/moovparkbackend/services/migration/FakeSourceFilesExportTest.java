package com.moovpark.moovparkbackend.services.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Xuất 4 file nguồn giả (FakeSourceFiles) ra đĩa để test tay wizard /admin/migration
 * (MIGRATION_CENTER_PLAN B11). Tắt mặc định; bật bằng env MIGRATION_SAMPLES_DIR:
 *
 *   MIGRATION_SAMPLES_DIR=../docs/migration-samples ./gradlew test --tests '*FakeSourceFilesExportTest'
 */
@EnabledIfEnvironmentVariable(named = "MIGRATION_SAMPLES_DIR", matches = ".+")
class FakeSourceFilesExportTest {

    @Test
    void exportSamples() throws IOException {
        Path dir = Paths.get(System.getenv("MIGRATION_SAMPLES_DIR"));
        Files.createDirectories(dir);
        Files.write(dir.resolve("a-excel-tay-vn.xlsx"), FakeSourceFiles.vietnameseHandmade());
        Files.write(dir.resolve("b-jackrabbit-like.xlsx"), FakeSourceFiles.jackrabbitLike());
        Files.write(dir.resolve("c-pos-kiotviet-like.xlsx"), FakeSourceFiles.posLike());
        Files.write(dir.resolve("d-pse-one-like.xlsx"), FakeSourceFiles.pseOneLike());
        assertTrue(Files.exists(dir.resolve("d-pse-one-like.xlsx")));
    }
}
