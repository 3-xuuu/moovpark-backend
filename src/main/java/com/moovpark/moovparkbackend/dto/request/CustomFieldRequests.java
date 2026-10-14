package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.CustomFieldDef;
import com.moovpark.moovparkbackend.models.enums.CustomFieldType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.Map;

public final class CustomFieldRequests {
    private CustomFieldRequests() {}

    /** Mã chữ thường, bắt đầu bằng chữ cái; không đổi được sau khi tạo (giá trị đã lưu trong phiếu khoá theo mã). */
    public record FieldRequest(
            @NotNull @Pattern(regexp = "^[a-z][a-z0-9_]{1,39}$", message = "code must be 2-40 chars: lowercase letters, digits, underscore") String code,
            @NotNull CustomFieldType type,
            String source,
            @NotEmpty Map<String, String> label,
            boolean required,
            List<CustomFieldDef.Option> options,
            Integer sortOrder,
            Boolean active
    ) {}
}
