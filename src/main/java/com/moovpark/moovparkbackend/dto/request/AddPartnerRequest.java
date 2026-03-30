package com.moovpark.moovparkbackend.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddPartnerRequest {
    private String email;
    private String centerName;
    private String phone;
}
