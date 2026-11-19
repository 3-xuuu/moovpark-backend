package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PlatformSetting;
import com.moovpark.moovparkbackend.repositories.PlatformSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TC-H-04: feature-flag overrides stored in `platform_settings`, layered on top of
 * the env-derived defaults. The settings screen writes here; the CRM config endpoint
 * reads the merged map, so a toggle takes effect without a redeploy.
 */
@Service
@RequiredArgsConstructor
public class PlatformSettingsService {

    private final PlatformSettingRepository repository;

    @Transactional(readOnly = true)
    public Map<String, Boolean> overrides() {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (PlatformSetting row : repository.findAll()) {
            out.put(row.getKey(), Boolean.parseBoolean(row.getValue()));
        }
        return out;
    }

    /** Apply DB overrides on top of a base map in place and return it. */
    public Map<String, Boolean> applyOverrides(Map<String, Boolean> base) {
        overrides().forEach(base::put);
        return base;
    }

    @Transactional
    public Map<String, Boolean> setFlag(String key, boolean value, Integer userId) {
        if (key == null || key.isBlank() || key.length() > 80) {
            throw new BusinessException("Invalid feature flag key.");
        }
        PlatformSetting row = repository.findById(key.trim()).orElseGet(PlatformSetting::new);
        row.setKey(key.trim());
        row.setValue(Boolean.toString(value));
        row.setUpdatedAt(LocalDateTime.now());
        row.setUpdatedByUserId(userId);
        repository.save(row);
        return overrides();
    }

    @Transactional
    public Map<String, Boolean> clearFlag(String key) {
        repository.deleteById(key);
        return overrides();
    }
}
