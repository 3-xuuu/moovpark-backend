package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.PlatformSetting;
import com.moovpark.moovparkbackend.repositories.PlatformSettingRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlatformSettingsServiceTest {

    private final PlatformSettingRepository repository = mock(PlatformSettingRepository.class);
    private final PlatformSettingsService service = new PlatformSettingsService(repository);

    @Test
    void dbOverrideWinsOverServerDefault() {
        PlatformSetting row = new PlatformSetting();
        row.setKey("leads");
        row.setValue("false");
        when(repository.findAll()).thenReturn(List.of(row));

        var features = service.applyOverrides(new java.util.LinkedHashMap<>(java.util.Map.of("leads", true, "reports", true)));

        assertThat(features).containsEntry("leads", false).containsEntry("reports", true);
    }

    @Test
    void setFlagUpsertsTheParsedValue() {
        PlatformSetting row = new PlatformSetting();
        row.setKey("sla");
        row.setValue("true");
        when(repository.findById("sla")).thenReturn(Optional.of(row));
        when(repository.save(any(PlatformSetting.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findAll()).thenReturn(List.of(row));

        var result = service.setFlag("sla", true, 7);

        assertThat(result).containsEntry("sla", true);
        assertThat(row.getUpdatedByUserId()).isEqualTo(7);
    }
}
