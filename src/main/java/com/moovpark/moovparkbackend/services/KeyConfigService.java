package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest;
import com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.*;

import java.util.List;

public interface KeyConfigService {

    List<KeyConfigSummary> listAllConfigs();

    KeyConfigSummary getConfig(Integer id);

    KeyConfigSummary saveConfig(SaveKeyConfigRequest request);

    void disableConfig(Integer id);

    List<KeyConfigHistory> getPriceHistory(Integer centerId, int passType);

    KeyConfigOverview getOverview();

    List<KeyConfigSummary> listByPartnerId(Integer partnerId);
}
