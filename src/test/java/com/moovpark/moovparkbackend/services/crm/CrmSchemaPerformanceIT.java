package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Canh các index phục vụ danh sách và follow-up CRM trên schema Flyway thật. */
@SpringBootTest
@ActiveProfiles("test")
class CrmSchemaPerformanceIT {

    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("CRM contacts có index cho sắp xếp và các bộ lọc chính")
    void contactListIndexesExist() {
        Set<String> indexes = Set.copyOf(jdbc.queryForList("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = current_schema() AND tablename = 'crm_contacts'
                """, String.class));

        assertThat(indexes).contains(
                "idx_crm_contacts_updated",
                "idx_crm_contacts_stage_updated",
                "idx_crm_contacts_source_updated",
                "idx_crm_contacts_owner_updated",
                "idx_crm_contacts_owner_follow_up");
    }
}
