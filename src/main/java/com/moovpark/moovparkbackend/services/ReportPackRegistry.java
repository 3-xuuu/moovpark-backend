package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.ReportPackSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ReportPackRegistry {
    private final ObjectMapper objectMapper;

    public List<ReportPackSummary> list() {
        List<ReportPackSummary> result = new ArrayList<>();
        for (JsonNode key : read("report-packs/index.json")) result.add(summary(get(key.asText())));
        return result;
    }

    public JsonNode get(String key) {
        if (key == null || !key.matches("[a-z0-9-]{1,64}")) throw new ResourceNotFoundException("Report pack not found.");
        JsonNode pack = read("report-packs/" + key + ".json");
        if (!key.equals(pack.path("key").asText())) throw new IllegalStateException("Report pack key mismatch: " + key);
        return pack;
    }

    private ReportPackSummary summary(JsonNode p) {
        return new ReportPackSummary(p.path("key").asText(), p.path("version").asInt(),
                objectMapper.convertValue(p.path("name"), objectMapper.getTypeFactory().constructMapType(java.util.Map.class, String.class, String.class)),
                objectMapper.convertValue(p.path("countryCodes"), objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)),
                p.path("defaultLocale").asText(),
                objectMapper.convertValue(p.path("reportLocales"), objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)));
    }

    private JsonNode read(String path) {
        try (var in = new ClassPathResource(path).getInputStream()) {
            return objectMapper.readTree(in);
        } catch (IOException ex) {
            throw new ResourceNotFoundException("Report pack not found.");
        }
    }
}
