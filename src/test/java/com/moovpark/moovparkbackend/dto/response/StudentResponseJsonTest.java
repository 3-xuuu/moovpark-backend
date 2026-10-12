package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StudentResponseJsonTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void studentSummaryUsesTheClassFieldNamesExpectedByAdminWeb() throws Exception {
        var summary = new StudentResponse.StudentSummary(
                7,
                "Nguyen Van An",
                LocalDate.of(2015, 4, 12),
                "Currently studying",
                false,
                "Piano 01",
                List.of(11),
                List.of(),
                "Nguyen Van Binh",
                "0900000000",
                "parent@example.com",
                2,
                true,
                List.of(new StudentResponse.ClassInfo(11, "Piano 01", false, "ACTIVE"))
        );

        var json = objectMapper.readTree(objectMapper.writeValueAsBytes(summary));

        assertThat(json.get("classNames").asText()).isEqualTo("Piano 01");
        assertThat(json.get("classes").get(0).get("className").asText()).isEqualTo("Piano 01");
        assertThat(json.has("classList")).isFalse();
    }
}
