package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.CustomFieldDef;
import com.moovpark.moovparkbackend.models.enums.CustomFieldType;

import java.util.List;
import java.util.Map;

public final class CustomFieldResponses {
    private CustomFieldResponses() {}

    public record FieldDto(Integer id, String scope, String code, CustomFieldType type, String source, Map<String, String> label, boolean required,
                           List<CustomFieldDef.Option> options, int sortOrder, boolean active) {}
}
