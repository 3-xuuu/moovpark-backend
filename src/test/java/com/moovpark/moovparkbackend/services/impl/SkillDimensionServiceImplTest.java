package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SkillDimensionRequests.UpsertSkillDimensionOverrideRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.SkillDimension;
import com.moovpark.moovparkbackend.repositories.SkillDimensionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SkillDimensionServiceImplTest {

    private SkillDimensionRepository repository;
    private SkillDimensionServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(SkillDimensionRepository.class);
        service = new SkillDimensionServiceImpl(repository);
    }

    @Test
    void effectiveDimensions_mergePartialTenantLabelsAndUseTenantOrder() {
        SkillDimension logic = dimension(1, null, "logic", "Logical thinking",
                Map.of("en", "Logical thinking", "vi", "Tư duy logic"), 10);
        SkillDimension creativity = dimension(2, null, "creativity", "Creativity",
                Map.of("en", "Creativity", "vi", "Sáng tạo"), 20);
        SkillDimension override = dimension(10, 7, "logic", "Problem solving",
                Map.of("en", "Problem solving"), 30);
        when(repository.findByPartnerIdIsNullOrderBySortOrderAscIdAsc())
                .thenReturn(List.of(logic, creativity));
        when(repository.findByPartnerIdOrderBySortOrderAscIdAsc(7)).thenReturn(List.of(override));

        var result = service.getEffectiveDimensions(7);

        assertThat(result).extracting(r -> r.key()).containsExactly("creativity", "logic");
        assertThat(result.get(1).overridden()).isTrue();
        assertThat(result.get(1).name()).isEqualTo("Problem solving");
        assertThat(result.get(1).nameI18n())
                .containsEntry("en", "Problem solving")
                .containsEntry("vi", "Tư duy logic");
    }

    @Test
    void upsertOverride_rejectsUnknownKey() {
        when(repository.findByPartnerIdIsNullAndKey("medical_label")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.upsertOverride(7, "medical_label",
                new UpsertSkillDimensionOverrideRequest("Label", Map.of(), 1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unknown canonical skill key");
    }

    @Test
    void canonicalKeys_areNormalizedAndDeduplicated() {
        when(repository.findByPartnerIdIsNullOrderBySortOrderAscIdAsc()).thenReturn(List.of(
                dimension(1, null, "logic", "Logic", Map.of(), 10),
                dimension(2, null, "collaboration", "Collaboration", Map.of(), 20)));

        assertThat(service.validateCanonicalKeys(List.of(" Logic ", "logic", "COLLABORATION")))
                .containsExactly("logic", "collaboration");
        assertThatThrownBy(() -> service.validateCanonicalKeys(List.of("adhd")))
                .isInstanceOf(BusinessException.class);
    }

    private SkillDimension dimension(int id, Integer partnerId, String key, String name,
                                     Map<String, String> labels, int order) {
        SkillDimension dimension = SkillDimension.builder()
                .partnerId(partnerId).key(key).name(name).nameI18n(labels).sortOrder(order).build();
        dimension.setId(id);
        return dimension;
    }
}
