package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EvidenceWorkspaceServiceIT {
    @Autowired EvidenceWorkspaceService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void uploadBatchLinkAndConfirm() {
        int root = jdbc.queryForObject(
                "INSERT INTO partners(name,partner_type) VALUES (?, 'CENTER') RETURNING id",
                Integer.class, "Evidence root " + UUID.randomUUID());
        int actor = jdbc.queryForObject(
                "INSERT INTO users(username,password) VALUES (?, 'x') RETURNING id",
                Integer.class, "evidence-" + UUID.randomUUID());
        int revenue = jdbc.queryForObject("""
                INSERT INTO revenue_ledger(complex_id,source_type,source_ref_id,gross_amount,complex_net,zone_net,occurred_at,currency_code)
                VALUES (?,'REGISTRATION_FEE',1,100,100,0,now(),'VND') RETURNING id
                """, Integer.class, root);

        assertThatThrownBy(() -> service.create(root, "2026-11", "CURRENCY", null,
                new MockMultipartFile("file", "bank.csv", "text/csv", "amount,currency,ref\n100,VND,STG-1".getBytes(StandardCharsets.UTF_8)), actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not enabled");

        ReflectionTestUtils.setField(service, "uploadEnabled", true);
        var batch = service.create(root, "2026-11", "CURRENCY", "bank statement",
                new MockMultipartFile("file", "bank.csv", "text/csv", "amount,currency,ref\n100,VND,STG-1".getBytes(StandardCharsets.UTF_8)), actor);

        assertThat(batch.files()).singleElement().satisfies(file -> {
            assertThat(file.fileName()).isEqualTo("bank.csv");
            assertThat(file.mimeType()).isEqualTo("text/csv");
            assertThat(file.sizeBytes()).isPositive();
            assertThat(file.checksumSha256()).hasSize(64);
        });
        assertThat(service.list(root)).singleElement().satisfies(row -> assertThat(row.id()).isEqualTo(batch.id()));
        assertThat(batch.links()).anySatisfy(link -> {
            assertThat(link.sourceType()).isEqualTo("REVENUE_LEDGER");
            assertThat(link.sourceRefId()).isEqualTo(revenue);
            assertThat(link.status()).isEqualTo("SUGGESTED");
        });

        var link = service.addLink(batch.id(),
                new EvidenceWorkspaceService.LinkRequest("INVOICE", 101, new BigDecimal("100.00"), "VND", "matched"), actor);
        assertThat(link.status()).isEqualTo("SUGGESTED");
        var confirmed = service.setLinkStatus(link.id(), "CONFIRMED");
        assertThat(confirmed.status()).isEqualTo("CONFIRMED");

        var file = service.download(batch.files().get(0).id());
        assertThat(new String(file.content(), StandardCharsets.UTF_8)).contains("amount,currency");
    }
}
