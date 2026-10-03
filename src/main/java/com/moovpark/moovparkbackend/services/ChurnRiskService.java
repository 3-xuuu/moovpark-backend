package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.Dashboard;

import java.time.LocalDate;
import java.util.List;

public interface ChurnRiskService {

    Dashboard assess(Integer rootTenantId, Integer branchId, List<Integer> partnerIds, LocalDate asOf);
}
