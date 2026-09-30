package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.SkillDimensionRequests.UpsertSkillDimensionOverrideRequest;
import com.moovpark.moovparkbackend.dto.response.SkillDimensionResponses.SkillDimensionResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.SkillDimension;
import com.moovpark.moovparkbackend.repositories.SkillDimensionRepository;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SkillDimensionServiceImpl implements SkillDimensionService {

    private static final Set<String> SUPPORTED_LANGS = Set.of("en", "vi", "zh", "th", "id", "ms", "es", "fr");

    private final SkillDimensionRepository repository;

    @Override
    @Transactional(readOnly = true)
    public List<SkillDimensionResponse> getEffectiveDimensions(Integer partnerId) {
        requirePartner(partnerId);
        Map<String, SkillDimension> overrides = new LinkedHashMap<>();
        repository.findByPartnerIdOrderBySortOrderAscIdAsc(partnerId)
                .forEach(dimension -> overrides.put(dimension.getKey(), dimension));

        return repository.findByPartnerIdIsNullOrderBySortOrderAscIdAsc().stream()
                .map(global -> toEffectiveResponse(global, overrides.get(global.getKey())))
                .sorted(Comparator.comparingInt(SkillDimensionResponse::sortOrder)
                        .thenComparing(SkillDimensionResponse::key))
                .toList();
    }

    @Override
    @Transactional
    public SkillDimensionResponse upsertOverride(Integer partnerId, String rawKey,
                                                  UpsertSkillDimensionOverrideRequest request) {
        requirePartner(partnerId);
        String key = normalizeKey(rawKey);
        SkillDimension global = globalOrThrow(key, rawKey);
        Map<String, String> nameI18n = normalizeI18n(request.nameI18n());

        SkillDimension override = repository.findByPartnerIdAndKey(partnerId, key)
                .orElseGet(() -> SkillDimension.builder().partnerId(partnerId).key(key).build());
        override.setName(request.name().trim());
        override.setNameI18n(nameI18n);
        override.setSortOrder(request.sortOrder());
        return toEffectiveResponse(global, repository.save(override));
    }

    @Override
    @Transactional
    public void deleteOverride(Integer partnerId, String rawKey) {
        requirePartner(partnerId);
        String key = normalizeKey(rawKey);
        globalOrThrow(key, rawKey);
        repository.findByPartnerIdAndKey(partnerId, key).ifPresent(repository::delete);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> getCanonicalKeys() {
        return repository.findByPartnerIdIsNullOrderBySortOrderAscIdAsc().stream()
                .map(SkillDimension::getKey)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public String validateOptionalCanonicalKey(String key) {
        if (key == null || key.isBlank()) return null;
        String normalized = normalizeKey(key);
        globalOrThrow(normalized, key);
        return normalized;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> validateCanonicalKeys(List<String> keys) {
        if (keys == null || keys.isEmpty()) return List.of();
        Set<String> canonicalKeys = getCanonicalKeys();
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String key : keys) {
            if (key == null || key.isBlank()) {
                throw new BusinessException("Target skill key cannot be blank.");
            }
            String normalizedKey = normalizeKey(key);
            if (!canonicalKeys.contains(normalizedKey)) {
                throw new BusinessException("Unknown canonical skill key: " + key);
            }
            normalized.add(normalizedKey);
        }
        return List.copyOf(normalized);
    }

    private String normalizeKey(String rawKey) {
        return rawKey == null ? "" : rawKey.trim().toLowerCase(Locale.ROOT);
    }

    private SkillDimension globalOrThrow(String normalizedKey, String rawKey) {
        return repository.findByPartnerIdIsNullAndKey(normalizedKey)
                .orElseThrow(() -> new BusinessException("Unknown canonical skill key: " + rawKey));
    }

    private void requirePartner(Integer partnerId) {
        if (partnerId == null) {
            throw new BusinessException("Tenant is required for a skill override.");
        }
    }

    private Map<String, String> normalizeI18n(Map<String, String> input) {
        if (input == null || input.isEmpty()) return Map.of();
        Map<String, String> normalized = new LinkedHashMap<>();
        input.forEach((rawLang, rawValue) -> {
            String lang = rawLang == null ? "" : rawLang.trim().toLowerCase(Locale.ROOT);
            if (!SUPPORTED_LANGS.contains(lang)) {
                throw new BusinessException("Unsupported skill label language: " + rawLang);
            }
            if (rawValue == null || rawValue.isBlank()) {
                throw new BusinessException("Skill label cannot be blank for language: " + lang);
            }
            normalized.put(lang, rawValue.trim());
        });
        return Map.copyOf(normalized);
    }

    private SkillDimensionResponse toEffectiveResponse(SkillDimension global, SkillDimension override) {
        SkillDimension effective = override != null ? override : global;
        Map<String, String> labels = new LinkedHashMap<>();
        if (global.getNameI18n() != null) labels.putAll(global.getNameI18n());
        if (override != null && override.getNameI18n() != null) labels.putAll(override.getNameI18n());
        return new SkillDimensionResponse(
                effective.getId(), global.getKey(), effective.getName(), Map.copyOf(labels),
                effective.getSortOrder(), override != null);
    }
}
